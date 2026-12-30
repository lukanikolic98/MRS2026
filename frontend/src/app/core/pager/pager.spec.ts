import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Pager } from './pager';

describe('Pager', () => {
  let fixture: ComponentFixture<Pager>;
  let element: HTMLElement;

  beforeEach(async () => {
    fixture = TestBed.createComponent(Pager);
    element = fixture.nativeElement as HTMLElement;
  });

  async function show(page: number, totalPages: number) {
    fixture.componentRef.setInput('page', page);
    fixture.componentRef.setInput('totalPages', totalPages);
    await fixture.whenStable();
  }

  const button = (label: string) =>
    element.querySelector<HTMLButtonElement>(`button[aria-label="${label}"]`)!;

  it('should show nothing when there is one page or none', async () => {
    await show(1, 1);
    expect(element.querySelector('nav')).toBeNull();

    await show(1, 0);
    expect(element.querySelector('nav')).toBeNull();
  });

  it('should show the page and ask for the next and the previous page', async () => {
    await show(2, 3);
    const asked: number[] = [];
    fixture.componentInstance.pageChange.subscribe((page) => asked.push(page));

    expect(element.querySelector('.current')?.textContent).toBe('Page 2 of 3');
    button('Next page').click();
    button('Previous page').click();

    expect(asked).toEqual([3, 1]);
  });

  it('should not go before the first page or after the last', async () => {
    await show(1, 3);
    expect(button('Previous page').disabled).toBe(true);
    expect(button('Next page').disabled).toBe(false);

    await show(3, 3);
    expect(button('Previous page').disabled).toBe(false);
    expect(button('Next page').disabled).toBe(true);
  });
});
