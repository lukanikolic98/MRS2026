import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';

import { DeleteRecipeDialog } from './delete-recipe-dialog';

describe('DeleteRecipeDialog', () => {
  it('should name the recipe and close with the answer of the author', async () => {
    const close = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: { title: 'Pancakes' } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    const fixture = TestBed.createComponent(DeleteRecipeDialog);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.textContent).toContain('Delete Pancakes?');
    const buttons = Array.from(element.querySelectorAll('button'));
    expect(buttons.map((b) => b.textContent?.trim())).toEqual(['Cancel', 'Delete']);

    buttons[0].click();
    expect(close).toHaveBeenLastCalledWith(false);
    buttons[1].click();
    expect(close).toHaveBeenLastCalledWith(true);
  });
});
