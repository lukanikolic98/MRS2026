import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  OnDestroy,
  OnInit,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  FormArray,
  FormControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import {
  MatAutocompleteModule,
  MatAutocompleteSelectedEvent,
} from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { Router } from '@angular/router';
import { Observable, finalize, forkJoin } from 'rxjs';

import { Catalog, CatalogIngredient, CatalogService } from '../../catalog/catalog.service';
import { ProfileService } from '../../profile/profile.service';
import { Recipe, RecipeService } from '../recipe.service';
import { SaveRecipeDialog } from '../save-recipe-dialog/save-recipe-dialog';

const MAX_TOTAL_SECONDS = 2_592_000;
const PHOTO_TYPES = ['image/png', 'image/jpeg', 'image/webp', 'image/gif'];
const MAX_PHOTO_BYTES = 2 * 1024 * 1024;

type IngredientRow = FormGroup<{
  ingredient: FormControl<CatalogIngredient>;
  quantity: FormControl<number | null>;
  unitId: FormControl<number | null>;
}>;

/**
 * A photo of a step or of the recipe, with the address it is shown from. A photo that was chosen
 * just now has its file. One the recipe already had (when editing) has none, only its address.
 */
interface ChosenPhoto {
  file: File | null;
  url: string;
}

const MAX_STEP_PHOTOS = 10;

type StepRow = FormGroup<{
  photos: FormControl<ChosenPhoto[]>;
  title: FormControl<string>;
  text: FormControl<string>;
  preparationType: FormControl<string | null>;
  hours: FormControl<number | null>;
  minutes: FormControl<number | null>;
}>;

const STEP_TEXT_MESSAGES: Record<string, string> = {
  required: 'Describe the step',
  pattern: 'Describe the step',
  maxlength: 'Use at most 2000 characters',
};

const QUANTITY_MESSAGES: Record<string, string> = {
  required: 'Enter a quantity',
  min: 'The quantity must be more than 0',
  max: 'The quantity can be at most 100000',
};

const UNIT_MESSAGES: Record<string, string> = { required: 'Choose a unit' };

type Field = 'title' | 'mealTypeId' | 'dishTypeId' | 'dietTypeIds' | 'servings' | 'story';

const MESSAGES: Record<Field, Record<string, string>> = {
  title: { required: 'Enter a title', maxlength: 'Use at most 150 characters' },
  mealTypeId: { required: 'Choose a meal type' },
  dishTypeId: { required: 'Choose a dish type' },
  dietTypeIds: { required: 'Choose at least one diet type' },
  story: { maxlength: 'Use at most 5000 characters' },
  servings: {
    required: 'Enter the number of servings',
    min: 'Use at least 1 serving',
    max: 'Use at most 100 servings',
  },
};

@Component({
  selector: 'app-recipe-form',
  imports: [
    ReactiveFormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
  ],
  templateUrl: './recipe-form.html',
  styleUrl: './recipe-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecipeForm implements OnInit, OnDestroy {
  /** The id of the recipe that is edited. Not set when a new recipe is made. */
  readonly id = input<string>();
  protected readonly editing = computed(() => this.id() !== undefined);

  private readonly recipes = inject(RecipeService);
  private readonly dialog = inject(MatDialog);
  private readonly catalogs = inject(CatalogService);
  private readonly profiles = inject(ProfileService);
  private readonly router = inject(Router);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  protected readonly form = this.formBuilder.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    mealTypeId: this.formBuilder.control<number | null>(null, Validators.required),
    dishTypeId: this.formBuilder.control<number | null>(null, Validators.required),
    dietTypeIds: this.formBuilder.control<number[]>([], Validators.required),
    servings: this.formBuilder.control<number | null>(null, [
      Validators.required,
      Validators.min(1),
      Validators.max(100),
    ]),
    story: ['', Validators.maxLength(5000)],
    hours: this.formBuilder.control<number | null>(0, [Validators.min(0), Validators.max(99)]),
    minutes: this.formBuilder.control<number | null>(0, [Validators.min(0), Validators.max(59)]),
    ingredients: new FormArray<IngredientRow>([]),
    steps: new FormArray<StepRow>([]),
  });

  /** The box that finds ingredients by name. It is not part of the recipe. */
  protected readonly search = new FormControl('', { nonNullable: true });
  private readonly searchText = toSignal(this.search.valueChanges, { initialValue: '' });

  protected readonly catalog = signal<Catalog | null>(null);
  protected readonly loadFailed = signal(false);
  /** Set when the recipe that should be edited is not there or is not mine. */
  protected readonly cannotEdit = signal<'missing' | 'not-mine' | null>(null);
  /** The region the recipe will be published with. */
  protected readonly region = signal<string | null>(null);
  protected readonly photo = signal<File | null>(null);
  protected readonly preview = signal<string | null>(null);
  protected readonly photoError = signal('');
  /** Additional photos of the recipe, shown after the story. */
  protected readonly extraPhotos = signal<ChosenPhoto[]>([]);
  protected readonly extraPhotosError = signal('');
  protected readonly maxStoryLength = 5000;
  /** Problems with the photos chosen for a step, by the key of the step. */
  protected readonly stepPhotoErrors = signal<Record<number, string>>({});
  protected readonly timeServerError = signal('');
  protected readonly submitted = signal(false);
  protected readonly submitting = signal(false);
  protected readonly failure = signal('');
  protected readonly accept = PHOTO_TYPES.join(',');

  private readonly formEvents = toSignal(this.form.events);

  /** Ingredients that match what was typed and are not in the recipe yet. */
  protected readonly matches = computed(() => {
    this.formEvents();
    const text = (this.searchText() ?? '').trim().toLowerCase();
    const added = new Set(
      this.form.controls.ingredients.controls.map((row) => row.controls.ingredient.value.id),
    );
    return (this.catalog()?.ingredients ?? [])
      .filter((i) => !added.has(i.id) && i.name.toLowerCase().includes(text))
      .slice(0, 30);
  });

  /** The allergens of the ingredients added so far. The server works out the same list. */
  protected readonly allergens = computed(() => {
    this.formEvents();
    const byId = new Map<number, string>();
    for (const row of this.form.controls.ingredients.controls) {
      row.controls.ingredient.value.allergens.forEach((a) => byId.set(a.id, a.name));
    }
    return [...byId.values()].sort((a, b) => a.localeCompare(b));
  });

  /** What each step shows: its errors only once it was touched or a publish was tried. */
  protected readonly stepRows = computed(() => {
    this.formEvents();
    const submitted = this.submitted();
    return this.form.controls.steps.controls.map((row) => {
      const { title, text, preparationType, hours, minutes } = row.controls;
      const durationTouched = submitted || hours.touched || minutes.touched;
      return {
        row,
        key: this.stepKey(row),
        photos: row.controls.photos.value,
        photoError: this.stepPhotoErrors()[this.stepKey(row)] ?? '',
        titleError: title.errors?.['server'] ?? (title.errors ? 'Use at most 150 characters' : ''),
        textError: this.ingredientError(text.errors, STEP_TEXT_MESSAGES, text.touched),
        typeError: this.ingredientError(
          preparationType.errors,
          { required: 'Choose a preparation type' },
          preparationType.touched,
        ),
        durationError:
          minutes.errors?.['server'] ?? (durationTouched ? (row.errors?.['duration'] ?? '') : ''),
      };
    });
  });

  private readonly stepKeys = new WeakMap<object, number>();
  private nextStepKey = 0;

  protected readonly ingredientRows = computed(() => {
    this.formEvents();
    return this.form.controls.ingredients.controls.map((row) => {
      const { ingredient, quantity, unitId } = row.controls;
      return {
        row,
        ingredient: ingredient.value,
        quantityError: this.ingredientError(quantity.errors, QUANTITY_MESSAGES, quantity.touched),
        unitError: this.ingredientError(unitId.errors, UNIT_MESSAGES, unitId.touched),
        ingredientError: ingredient.errors?.['server'] ?? '',
      };
    });
  });

  protected readonly errors = computed(() => {
    this.formEvents();
    const messages = {} as Record<Field, string>;
    for (const field of Object.keys(MESSAGES) as Field[]) {
      const errors = this.form.controls[field].errors;
      messages[field] = errors
        ? (errors['server'] ?? MESSAGES[field][Object.keys(errors)[0]] ?? '')
        : '';
    }
    return messages;
  });

  /** The sum of the step times. Zero while no step has a time. */
  protected readonly stepsTotal = computed(() => {
    this.formEvents();
    return this.form.controls.steps.controls.reduce(
      (sum, row) => sum + (this.stepSeconds(row) ?? 0),
      0,
    );
  });

  /** The total time in seconds, or null when it is not a whole number of hours and minutes. */
  protected readonly totalSeconds = computed(() => {
    this.formEvents();
    if (this.stepsTotal() > 0) {
      return this.stepsTotal();
    }
    const { hours, minutes } = this.form.controls;
    if (hours.invalid || minutes.invalid) {
      return null;
    }
    return (hours.value ?? 0) * 3600 + (minutes.value ?? 0) * 60;
  });

  protected readonly timeError = computed(() => {
    const total = this.totalSeconds();
    if (this.timeServerError()) {
      return this.timeServerError();
    }
    if (this.stepsTotal() > MAX_TOTAL_SECONDS) {
      return 'The steps add up to more than 30 days';
    }
    if (
      !this.submitted() &&
      !(this.form.controls.hours.touched || this.form.controls.minutes.touched)
    ) {
      return '';
    }
    if (total === null) {
      return 'Use 0 to 99 hours and 0 to 59 minutes';
    }
    return total < 60 ? 'Enter the total time' : '';
  });

  /** The time typed by hand, kept while the step times take over the total. */
  private typedTime: { hours: number | null; minutes: number | null } | null = null;

  constructor() {
    // Once a step has a time the total is their sum, so it can no longer be typed.
    effect(() => {
      const sum = this.stepsTotal();
      const { hours, minutes } = this.form.controls;
      if (sum > 0) {
        this.typedTime ??= { hours: hours.value, minutes: minutes.value };
        hours.setValue(Math.floor(sum / 3600), { emitEvent: false });
        minutes.setValue(Math.floor((sum % 3600) / 60), { emitEvent: false });
        hours.disable({ emitEvent: false });
        minutes.disable({ emitEvent: false });
      } else if (this.typedTime) {
        hours.enable({ emitEvent: false });
        minutes.enable({ emitEvent: false });
        hours.setValue(this.typedTime.hours, { emitEvent: false });
        minutes.setValue(this.typedTime.minutes, { emitEvent: false });
        this.typedTime = null;
      }
    });
  }

  ngOnInit(): void {
    this.load();
    if (!this.editing()) {
      this.profiles.myProfile().subscribe({
        next: (profile) => this.region.set(profile.region),
        error: () => undefined,
      });
    }
  }

  ngOnDestroy(): void {
    this.dropPreview();
    this.extraPhotos().forEach((photo) => this.release(photo.url));
    this.form.controls.steps.controls.forEach((row) =>
      row.controls.photos.value.forEach((photo) => this.release(photo.url)),
    );
  }

  /** Previews made from chosen files are given back. Addresses from the server are left alone. */
  private release(url: string): void {
    if (url.startsWith('blob:')) {
      URL.revokeObjectURL(url);
    }
  }

  protected load(): void {
    this.loadFailed.set(false);
    const id = this.id();
    if (id === undefined) {
      this.catalogs.catalog().subscribe({
        next: (catalog) => this.catalog.set(catalog),
        error: () => this.loadFailed.set(true),
      });
      return;
    }
    // Editing needs the recipe, the options and who I am, and the form shows up only when it has all.
    forkJoin([
      this.catalogs.catalog(),
      this.recipes.recipe(id),
      this.profiles.myProfile(),
    ]).subscribe({
      next: ([catalog, recipe, me]) => {
        if (recipe.author !== me.username) {
          this.cannotEdit.set('not-mine');
          return;
        }
        this.fillFrom(recipe, catalog);
        this.region.set(recipe.region);
        this.catalog.set(catalog);
      },
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 404) {
          this.cannotEdit.set('missing');
        } else {
          this.loadFailed.set(true);
        }
      },
    });
  }

  /** Opens the form with what the recipe has now. */
  private fillFrom(recipe: Recipe, catalog: Catalog): void {
    const controls = this.form.controls;
    controls.title.setValue(recipe.title);
    controls.mealTypeId.setValue(recipe.mealType.id);
    controls.dishTypeId.setValue(recipe.dishType.id);
    controls.dietTypeIds.setValue(recipe.dietTypes.map((type) => type.id));
    controls.servings.setValue(recipe.servings);
    controls.story.setValue(recipe.story ?? '');
    // Before the steps are added, so that the typed time is not lost when the steps take it over.
    controls.hours.setValue(Math.floor(recipe.totalTimeSeconds / 3600));
    controls.minutes.setValue(Math.floor((recipe.totalTimeSeconds % 3600) / 60));
    for (const line of recipe.ingredients) {
      const ingredient = catalog.ingredients.find((i) => i.id === line.ingredientId);
      if (ingredient) {
        controls.ingredients.push(this.ingredientRow(ingredient, line.quantity, line.unit.id));
      }
    }
    for (const step of recipe.steps) {
      const seconds = step.durationSeconds ?? 0;
      controls.steps.push(
        this.stepRow({
          title: step.title ?? '',
          text: step.text,
          preparationType: step.preparationType.code,
          hours: Math.floor(seconds / 3600),
          minutes: Math.floor((seconds % 3600) / 60),
          photos: step.photos.map((url) => ({ file: null, url })),
        }),
      );
    }
    this.extraPhotos.set(recipe.photos.map((url) => ({ file: null, url })));
    this.preview.set(recipe.mainPhoto);
  }

  protected addIngredient(event: MatAutocompleteSelectedEvent): void {
    const ingredient = event.option.value as CatalogIngredient;
    this.form.controls.ingredients.push(this.ingredientRow(ingredient, null, ingredient.unit.id));
    this.search.setValue('');
  }

  private ingredientRow(
    ingredient: CatalogIngredient,
    quantity: number | null,
    unitId: number,
  ): IngredientRow {
    return this.formBuilder.group({
      ingredient: this.formBuilder.control(ingredient),
      quantity: this.formBuilder.control<number | null>(quantity, [
        ...(ingredient.quantityOptional ? [] : [Validators.required]),
        Validators.min(0.001),
        Validators.max(100000),
      ]),
      unitId: this.formBuilder.control<number | null>(unitId, Validators.required),
    });
  }

  protected addStep(): void {
    this.form.controls.steps.push(this.stepRow());
  }

  private stepRow(
    initial: {
      title: string;
      text: string;
      preparationType: string;
      hours: number;
      minutes: number;
      photos: ChosenPhoto[];
    } = { title: '', text: '', preparationType: '', hours: 0, minutes: 0, photos: [] },
  ): StepRow {
    return this.formBuilder.group(
      {
        photos: this.formBuilder.control<ChosenPhoto[]>(initial.photos),
        title: [initial.title, Validators.maxLength(150)],
        text: [
          initial.text,
          [Validators.required, Validators.pattern(/\S/), Validators.maxLength(2000)],
        ],
        preparationType: this.formBuilder.control<string | null>(
          initial.preparationType || null,
          Validators.required,
        ),
        hours: this.formBuilder.control<number | null>(initial.hours),
        minutes: this.formBuilder.control<number | null>(initial.minutes),
      },
      { validators: (group) => this.durationErrors(group as StepRow) },
    );
  }

  protected removeStep(index: number): void {
    const steps = this.form.controls.steps;
    steps.at(index).controls.photos.value.forEach((photo) => this.release(photo.url));
    steps.removeAt(index);
  }

  protected chooseStepPhotos(index: number, event: Event): void {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    // Lets the same files be chosen again after removing them.
    input.value = '';
    const row = this.form.controls.steps.at(index);
    const { photos, error } = this.addPhotos(row.controls.photos.value, files, 'per step');
    row.controls.photos.setValue(photos);
    this.setStepPhotoError(row, error);
  }

  protected chooseExtraPhotos(event: Event): void {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = '';
    const { photos, error } = this.addPhotos(this.extraPhotos(), files, 'in all');
    this.extraPhotos.set(photos);
    this.extraPhotosError.set(error);
  }

  protected removeExtraPhoto(index: number): void {
    const photos = [...this.extraPhotos()];
    this.release(photos.splice(index, 1)[0].url);
    this.extraPhotos.set(photos);
    this.extraPhotosError.set('');
  }

  /** Adds the files that can be used to the photos already chosen and says why others were left out. */
  private addPhotos(
    chosen: ChosenPhoto[],
    files: File[],
    where: string,
  ): { photos: ChosenPhoto[]; error: string } {
    const photos = [...chosen];
    let error = '';
    for (const file of files) {
      if (!PHOTO_TYPES.includes(file.type)) {
        error = 'Use PNG, JPEG, WebP or GIF images';
      } else if (file.size > MAX_PHOTO_BYTES) {
        error = 'A photo is too large. Choose photos up to 2 MB each.';
      } else if (photos.length >= MAX_STEP_PHOTOS) {
        error = `Use at most ${MAX_STEP_PHOTOS} photos ${where}`;
      } else {
        photos.push({ file, url: URL.createObjectURL(file) });
      }
    }
    return { photos, error };
  }

  protected removeStepPhoto(index: number, photoIndex: number): void {
    const row = this.form.controls.steps.at(index);
    const photos = [...row.controls.photos.value];
    const [removed] = photos.splice(photoIndex, 1);
    this.release(removed.url);
    row.controls.photos.setValue(photos);
    this.setStepPhotoError(row, '');
  }

  private setStepPhotoError(row: StepRow, message: string): void {
    this.stepPhotoErrors.update((errors) => ({ ...errors, [this.stepKey(row)]: message }));
  }

  /** Moves a step one place up (-1) or down (1). */
  protected moveStep(index: number, direction: -1 | 1): void {
    const steps = this.form.controls.steps;
    const target = index + direction;
    if (target < 0 || target >= steps.length) {
      return;
    }
    const row = steps.at(index);
    steps.removeAt(index);
    steps.insert(target, row);
  }

  protected durationRequired(code: string | null): boolean {
    return !!this.catalog()?.preparationTypes.find((t) => t.code === code)?.durationRequired;
  }

  private stepKey(row: StepRow): number {
    let key = this.stepKeys.get(row);
    if (key === undefined) {
      key = this.nextStepKey++;
      this.stepKeys.set(row, key);
    }
    return key;
  }

  private stepSeconds(row: StepRow): number | null {
    const { hours, minutes } = row.controls;
    const h = hours.value ?? 0;
    const m = minutes.value ?? 0;
    return Number.isInteger(h) && Number.isInteger(m) && h >= 0 && h <= 99 && m >= 0 && m <= 59
      ? h * 3600 + m * 60
      : null;
  }

  /** The duration is needed for the types that use heat. */
  private durationErrors(row: StepRow): { duration: string } | null {
    const seconds = this.stepSeconds(row);
    if (seconds === null) {
      return { duration: 'Use 0 to 99 hours and 0 to 59 minutes' };
    }
    return seconds === 0 && this.durationRequired(row.controls.preparationType.value)
      ? { duration: 'Enter a duration' }
      : null;
  }

  protected removeIngredient(index: number): void {
    this.form.controls.ingredients.removeAt(index);
  }

  protected choosePhoto(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    // Lets the same file be chosen again after removing it.
    input.value = '';
    if (!file) {
      return;
    }
    if (!PHOTO_TYPES.includes(file.type)) {
      this.photoError.set('Use a PNG, JPEG, WebP or GIF image');
    } else if (file.size > MAX_PHOTO_BYTES) {
      this.photoError.set('The photo is too large. Choose one up to 2 MB.');
    } else {
      this.photoError.set('');
      this.dropPreview();
      this.photo.set(file);
      this.preview.set(URL.createObjectURL(file));
    }
  }

  protected removePhoto(): void {
    this.dropPreview();
    this.photo.set(null);
  }

  protected publish(): void {
    if (this.submitting()) {
      return;
    }
    this.submitted.set(true);
    this.failure.set('');
    const total = this.totalSeconds();
    // The cover is there when one was chosen, or when the recipe being edited still has its own.
    const photo = this.photo();
    const hasCover = !!photo || !!this.preview();
    if (!hasCover) {
      this.photoError.set('Choose a cover photo');
    }
    this.form.markAllAsTouched();
    if (
      this.form.invalid ||
      total === null ||
      total < 60 ||
      total > MAX_TOTAL_SECONDS ||
      !hasCover
    ) {
      return;
    }
    const value = this.form.getRawValue();
    const steps = this.form.controls.steps.controls.map((row) => this.stepSeconds(row));
    const editing = this.editing();
    // A photo with no file is one the recipe already has, so it is named and not sent again.
    const kept = (photos: ChosenPhoto[]) => photos.filter((p) => !p.file).map((p) => p.url);
    const added = (photos: ChosenPhoto[]) => photos.flatMap((p) => (p.file ? [p.file] : []));
    const recipe = {
      title: value.title.trim(),
      mealTypeId: value.mealTypeId!,
      dishTypeId: value.dishTypeId!,
      dietTypeIds: value.dietTypeIds,
      servings: value.servings!,
      totalTimeSeconds: total,
      ingredients: value.ingredients.map((row) => ({
        ingredientId: row.ingredient.id,
        quantity: row.quantity,
        unitId: row.unitId!,
      })),
      story: value.story.trim() || null,
      ...(editing ? { keepPhotos: kept(this.extraPhotos()) } : {}),
      steps: value.steps.map((step, i) => ({
        title: step.title.trim() || null,
        text: step.text.trim(),
        preparationType: step.preparationType!,
        durationSeconds: steps[i] || null,
        ...(editing ? { keepPhotos: kept(step.photos) } : {}),
      })),
    };
    const stepFiles = value.steps.map((step) => added(step.photos));
    const extraFiles = added(this.extraPhotos());
    const id = this.id();
    if (id === undefined) {
      this.send(this.recipes.create(recipe, photo!, stepFiles, extraFiles));
      return;
    }
    // Saving changes asks first. Cancelling leaves the form as it is.
    this.dialog
      .open(SaveRecipeDialog, { data: { title: value.title.trim() } })
      .afterClosed()
      .subscribe((confirmed) => {
        if (confirmed === true) {
          this.send(this.recipes.update(Number(id), recipe, photo, stepFiles, extraFiles));
        }
      });
  }

  private send(request: Observable<Recipe>): void {
    this.submitting.set(true);
    request.pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (recipe) => void this.router.navigate(['/recipes', recipe.id]),
      error: (error: unknown) => this.showServerErrors(error),
    });
  }

  private showServerErrors(error: unknown): void {
    const messages: Record<string, string> =
      error instanceof HttpErrorResponse ? (error.error?.errors ?? {}) : {};
    let shown = false;
    for (const field of Object.keys(MESSAGES) as Field[]) {
      if (messages[field]) {
        this.form.controls[field].setErrors({ server: messages[field] });
        this.form.controls[field].markAsTouched();
        shown = true;
      }
    }
    this.form.controls.ingredients.controls.forEach((row, index) => {
      for (const name of ['ingredientId', 'quantity', 'unitId'] as const) {
        const message = messages[`ingredients[${index}].${name}`];
        if (message) {
          const control = name === 'ingredientId' ? row.controls.ingredient : row.controls[name];
          control.setErrors({ server: message });
          control.markAsTouched();
          shown = true;
        }
      }
    });
    this.form.controls.steps.controls.forEach((row, index) => {
      const fields = {
        title: row.controls.title,
        text: row.controls.text,
        preparationType: row.controls.preparationType,
        durationSeconds: row.controls.minutes,
      };
      for (const [name, control] of Object.entries(fields)) {
        const message = messages[`steps[${index}].${name}`];
        if (message) {
          control.setErrors({ server: message });
          control.markAsTouched();
          shown = true;
        }
      }
    });
    this.form.controls.steps.controls.forEach((row, index) => {
      const message = messages[`stepPhotos[${index}]`];
      if (message) {
        this.setStepPhotoError(row, message);
        shown = true;
      }
    });
    if (messages['extraPhotos']) {
      this.extraPhotosError.set(messages['extraPhotos']);
      shown = true;
    }
    const photo = messages['photo'] ?? messages['image'];
    if (photo) {
      this.photoError.set(photo);
      shown = true;
    }
    if (messages['totalTimeSeconds']) {
      this.timeServerError.set(messages['totalTimeSeconds']);
      shown = true;
    }
    if (!shown) {
      this.failure.set(
        messages['form'] ??
          (this.editing()
            ? "We couldn't save the changes. Please try again."
            : "We couldn't publish the recipe. Please try again."),
      );
    }
  }

  private ingredientError(
    errors: Record<string, unknown> | null,
    messages: Record<string, string>,
    touched: boolean,
  ): string {
    if (!errors || !touched) {
      return '';
    }
    return (errors['server'] as string) ?? messages[Object.keys(errors)[0]] ?? '';
  }

  private dropPreview(): void {
    const preview = this.preview();
    if (preview) {
      this.release(preview);
    }
    this.preview.set(null);
  }
}
