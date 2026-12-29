import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  OnInit,
  computed,
  inject,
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
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';

import { Catalog, CatalogIngredient, CatalogService } from '../../catalog/catalog.service';
import { ProfileService } from '../../profile/profile.service';
import { RecipeService } from '../recipe.service';

const PHOTO_TYPES = ['image/png', 'image/jpeg', 'image/webp', 'image/gif'];
const MAX_PHOTO_BYTES = 2 * 1024 * 1024;

type IngredientRow = FormGroup<{
  ingredient: FormControl<CatalogIngredient>;
  quantity: FormControl<number | null>;
  unitId: FormControl<number | null>;
}>;

const QUANTITY_MESSAGES: Record<string, string> = {
  required: 'Enter a quantity',
  min: 'The quantity must be more than 0',
  max: 'The quantity can be at most 100000',
};

const UNIT_MESSAGES: Record<string, string> = { required: 'Choose a unit' };

type Field = 'title' | 'mealTypeId' | 'dishTypeId' | 'dietTypeIds' | 'servings';

const MESSAGES: Record<Field, Record<string, string>> = {
  title: { required: 'Enter a title', maxlength: 'Use at most 150 characters' },
  mealTypeId: { required: 'Choose a meal type' },
  dishTypeId: { required: 'Choose a dish type' },
  dietTypeIds: { required: 'Choose at least one diet type' },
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
  private readonly recipes = inject(RecipeService);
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
    hours: this.formBuilder.control<number | null>(0, [Validators.min(0), Validators.max(99)]),
    minutes: this.formBuilder.control<number | null>(0, [Validators.min(0), Validators.max(59)]),
    ingredients: new FormArray<IngredientRow>([]),
  });

  /** The box that finds ingredients by name. It is not part of the recipe. */
  protected readonly search = new FormControl('', { nonNullable: true });
  private readonly searchText = toSignal(this.search.valueChanges, { initialValue: '' });

  protected readonly catalog = signal<Catalog | null>(null);
  protected readonly loadFailed = signal(false);
  /** The region the recipe will be published with. */
  protected readonly region = signal<string | null>(null);
  protected readonly photo = signal<File | null>(null);
  protected readonly preview = signal<string | null>(null);
  protected readonly photoError = signal('');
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

  /** The total time in seconds, or null when it is not a whole number of hours and minutes. */
  protected readonly totalSeconds = computed(() => {
    this.formEvents();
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

  ngOnInit(): void {
    this.load();
    this.profiles.myProfile().subscribe({
      next: (profile) => this.region.set(profile.region),
      error: () => undefined,
    });
  }

  ngOnDestroy(): void {
    this.dropPreview();
  }

  protected load(): void {
    this.loadFailed.set(false);
    this.catalogs.catalog().subscribe({
      next: (catalog) => this.catalog.set(catalog),
      error: () => this.loadFailed.set(true),
    });
  }

  protected addIngredient(event: MatAutocompleteSelectedEvent): void {
    const ingredient = event.option.value as CatalogIngredient;
    this.form.controls.ingredients.push(
      this.formBuilder.group({
        ingredient: this.formBuilder.control(ingredient),
        quantity: this.formBuilder.control<number | null>(null, [
          ...(ingredient.quantityOptional ? [] : [Validators.required]),
          Validators.min(0.001),
          Validators.max(100000),
        ]),
        unitId: this.formBuilder.control<number | null>(ingredient.unit.id, Validators.required),
      }),
    );
    this.search.setValue('');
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
    const photo = this.photo();
    if (!photo) {
      this.photoError.set('Choose a photo');
    }
    this.form.markAllAsTouched();
    if (this.form.invalid || total === null || total < 60 || !photo) {
      return;
    }
    const value = this.form.getRawValue();
    this.submitting.set(true);
    this.recipes
      .create(
        {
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
        },
        photo,
      )
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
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
      this.failure.set(messages['form'] ?? "We couldn't publish the recipe. Please try again.");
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
      URL.revokeObjectURL(preview);
    }
    this.preview.set(null);
  }
}
