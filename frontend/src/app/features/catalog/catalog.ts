import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';

import { Catalog as CatalogData, CatalogItem, CatalogService } from './catalog.service';

interface Group {
  title: string;
  items: CatalogItem[];
}

/** Shows the values recipes are written with: types, categories, allergens and ingredients. */
@Component({
  selector: 'app-catalog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatChipsModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './catalog.html',
  styleUrl: './catalog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Catalog implements OnInit {
  private readonly service = inject(CatalogService);

  protected readonly catalog = signal<CatalogData | null>(null);
  protected readonly failed = signal(false);
  protected readonly filter = new FormControl('', { nonNullable: true });
  private readonly filterText = toSignal(this.filter.valueChanges, { initialValue: '' });

  protected readonly groups = computed<Group[]>(() => {
    const catalog = this.catalog();
    return catalog
      ? [
          { title: 'Meal types', items: catalog.mealTypes },
          { title: 'Dish types', items: catalog.dishTypes },
          { title: 'Diet types', items: catalog.dietTypes },
          { title: 'Ingredient categories', items: catalog.ingredientCategories },
          { title: 'Allergens', items: catalog.allergens },
        ]
      : [];
  });

  protected readonly ingredients = computed(() => {
    const text = this.filterText().trim().toLowerCase();
    const all = this.catalog()?.ingredients ?? [];
    return text
      ? all.filter(
          (i) =>
            i.name.toLowerCase().includes(text) ||
            i.category.name.toLowerCase().includes(text) ||
            i.allergens.some((a) => a.name.toLowerCase().includes(text)),
        )
      : all;
  });

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.failed.set(false);
    this.service.catalog().subscribe({
      next: (catalog) => this.catalog.set(catalog),
      error: () => this.failed.set(true),
    });
  }
}
