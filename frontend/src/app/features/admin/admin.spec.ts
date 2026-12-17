import { TestBed } from '@angular/core/testing';

import { Admin } from './admin';

describe('Admin', () => {
  it('should show the admin page', async () => {
    const fixture = TestBed.createComponent(Admin);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('h1')?.textContent).toBe('Admin');
  });
});
