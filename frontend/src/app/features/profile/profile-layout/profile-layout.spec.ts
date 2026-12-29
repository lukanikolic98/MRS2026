import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { ProfileLayout } from './profile-layout';

@Component({
  imports: [ProfileLayout],
  template: `<app-profile-layout
    ><p sidebar>Side</p>
    <p>Middle</p></app-profile-layout
  >`,
})
class Host {}

describe('ProfileLayout', () => {
  it('should put the sidebar content on the left and the rest in the middle', async () => {
    const fixture = TestBed.createComponent(Host);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('aside')?.textContent).toContain('Side');
    expect(element.querySelector('section')?.textContent).toContain('Middle');
    expect(element.querySelector('aside')?.textContent).not.toContain('Middle');
  });
});
