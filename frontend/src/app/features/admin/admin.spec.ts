import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';

import { Admin } from './admin';
import { AdminUser } from './admin.service';

const CHEF: AdminUser = { id: 2, username: 'chef', email: 'chef@example.com', role: 'ROLE_USER' };
const ADMIN: AdminUser = { id: 1, username: 'admin', email: 'a@example.com', role: 'ROLE_ADMIN' };

describe('Admin', () => {
  let fixture: ComponentFixture<Admin>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(Admin);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    // The search waits a moment after typing before it asks the server.
    await new Promise((resolve) => setTimeout(resolve, 300));
  });

  afterEach(() => http.verify());

  async function listed(users: AdminUser[]) {
    http.expectOne((r) => r.url === '/api/admin/users').flush(users);
    await fixture.whenStable();
  }

  it('should list users and mark the administrators', async () => {
    await listed([ADMIN, CHEF]);

    expect(element.querySelector('h1')?.textContent).toBe('Admin');
    expect(element.querySelectorAll('li').length).toBe(2);
    expect(element.querySelectorAll('li')[0].textContent).toContain('Admin');
    expect(element.querySelectorAll('li')[0].querySelector('button')).toBeNull();
    expect(element.querySelectorAll('li')[1].querySelector('button')?.textContent).toContain(
      'Make admin',
    );
  });

  it('should only grant the role after confirming', async () => {
    await listed([CHEF]);
    const open = vi
      .spyOn(TestBed.inject(MatDialog), 'open')
      .mockReturnValue({ afterClosed: () => of(false) } as never);

    element.querySelector('li button')!.dispatchEvent(new Event('click'));
    await fixture.whenStable();

    expect(open).toHaveBeenCalled();
    http.expectNone('/api/admin/users/2/admin');
  });

  it('should grant the role and show it once confirmed', async () => {
    await listed([CHEF]);
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of(true),
    } as never);

    element.querySelector('li button')!.dispatchEvent(new Event('click'));
    http.expectOne('/api/admin/users/2/admin').flush({ ...CHEF, role: 'ROLE_ADMIN' });
    await fixture.whenStable();

    expect(element.querySelector('li')?.textContent).toContain('Admin');
    expect(element.querySelector('li button')).toBeNull();
  });

  it('should say when there are no users', async () => {
    await listed([]);

    expect(element.textContent).toContain('No users found');
  });

  it('should say when loading fails', async () => {
    http
      .expectOne((r) => r.url === '/api/admin/users')
      .flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't load");
  });
});
