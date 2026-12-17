import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Profile } from '../profile.service';
import { ProfileImage } from './profile-image';

const SAVED: Profile = {
  username: 'chef',
  profileImage: '/api/images/new.png',
  region: null,
  biography: null,
  publishedRecipes: 0,
};

describe('ProfileImage', () => {
  let fixture: ComponentFixture<ProfileImage>;
  let element: HTMLElement;
  let http: HttpTestingController;
  let changed: Profile[];

  beforeEach(async () => {
    vi.stubGlobal(
      'URL',
      Object.assign(URL, {
        createObjectURL: vi.fn(() => 'blob:preview'),
        revokeObjectURL: vi.fn(),
      }),
    );
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(ProfileImage);
    fixture.componentRef.setInput('username', 'chef');
    changed = [];
    fixture.componentInstance.changed.subscribe((profile) => changed.push(profile));
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => {
    http.verify();
    vi.unstubAllGlobals();
  });

  async function choose(file: File) {
    const input = element.querySelector<HTMLInputElement>('input[type="file"]')!;
    Object.defineProperty(input, 'files', { value: [file], configurable: true });
    input.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  }

  const png = (size = 10) => new File([new Uint8Array(size)], 'me.png', { type: 'image/png' });

  it('should show the default image until one is saved', () => {
    expect(element.querySelector('mat-icon.default')).not.toBeNull();
    expect(element.textContent).toContain('Change image');
  });

  it('should preview the chosen image and wait for a save', async () => {
    await choose(png());

    expect(element.querySelector('img.avatar')?.getAttribute('src')).toBe('blob:preview');
    expect(element.textContent).toContain('Save image');
    http.expectNone('/api/profile/image');
  });

  it('should save the image and report the updated profile', async () => {
    await choose(png());
    (element.querySelectorAll('button')[0] as HTMLButtonElement).click();

    const request = http.expectOne('/api/profile/image');
    expect((request.request.body as FormData).get('image')).toBeInstanceOf(File);
    request.flush(SAVED);
    await fixture.whenStable();

    expect(changed).toEqual([SAVED]);
    expect(element.textContent).toContain('Change image');
  });

  it('should go back to the saved image when cancelled', async () => {
    await choose(png());
    (element.querySelectorAll('button')[1] as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(element.querySelector('mat-icon.default')).not.toBeNull();
    http.expectNone('/api/profile/image');
  });

  it('should refuse a file that is not an image or is too large', async () => {
    await choose(new File(['hello'], 'notes.txt', { type: 'text/plain' }));
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'PNG, JPEG, WebP or GIF',
    );

    await choose(png(3 * 1024 * 1024));
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('too large');
    expect(element.textContent).not.toContain('Save image');
  });

  it('should say so when saving fails and keep the choice', async () => {
    await choose(png());
    (element.querySelectorAll('button')[0] as HTMLButtonElement).click();

    http.expectOne('/api/profile/image').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't save");
    expect(element.textContent).toContain('Save image');
    expect(changed).toEqual([]);
  });
});
