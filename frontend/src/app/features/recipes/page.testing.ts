import { Page } from './recipe.service';

/** A list that fits on one page, as the server sends it. */
export function onePage<T>(items: T[]): Page<T> {
  return { items, page: 1, totalPages: 1, totalItems: items.length };
}
