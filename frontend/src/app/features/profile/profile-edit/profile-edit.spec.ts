import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Profile } from '../profile.service';
import { ProfileEdit } from './profile-edit';

const PROFILE: Profile = {
  username: 'chef',
  profileImage: null,
  region: 'Belgrade',
  biography: null,
  publishedRecipes: 0,
};

describe('ProfileEdit', () => {
  let fixture: ComponentFixture<ProfileEdit>;
  let element: HTMLElement;
  let http: HttpTestingController;
  let saved: Profile[];
  let cancelled: number;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(ProfileEdit);
    fixture.componentRef.setInput('profile', PROFILE);
    saved = [];
    cancelled = 0;
    fixture.componentInstance.saved.subscribe((profile) => saved.push(profile));
    fixture.componentInstance.cancelled.subscribe(() => cancelled++);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  const inputs = () => element.querySelectorAll('input, textarea') as NodeListOf<HTMLInputElement>;

  function type(index: number, value: string) {
    inputs()[index].value = value;
    inputs()[index].dispatchEvent(new Event('input'));
  }

  it('should show the current values and a read-only username', () => {
    expect(inputs()[0].value).toBe('chef');
    expect(inputs()[0].readOnly).toBe(true);
    expect(inputs()[1].value).toBe('Belgrade');
    expect(inputs()[2].value).toBe('');
  });

  it('should save the changes and report the updated profile', async () => {
    type(1, 'Novi Sad');
    type(2, 'I love soup');
    element.querySelector('form')!.dispatchEvent(new Event('submit'));

    const request = http.expectOne('/api/profile/me');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ region: 'Novi Sad', biography: 'I love soup' });
    const updated = { ...PROFILE, region: 'Novi Sad', biography: 'I love soup' };
    request.flush(updated);
    await fixture.whenStable();

    expect(saved).toEqual([updated]);
  });

  it('should show a server error under its field', async () => {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    http
      .expectOne('/api/profile/me')
      .flush(
        { errors: { region: 'Use at most 100 characters' } },
        { status: 400, statusText: 'Bad' },
      );
    await fixture.whenStable();

    expect(saved).toEqual([]);
    expect(element.querySelector('mat-error')?.textContent).toContain('at most 100');
  });

  it('should say so when saving fails', async () => {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/profile/me').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't save");
  });

  it('should leave without saving when cancelled', () => {
    (element.querySelectorAll('button')[1] as HTMLButtonElement).click();

    expect(cancelled).toBe(1);
    http.expectNone('/api/profile/me');
  });
});
