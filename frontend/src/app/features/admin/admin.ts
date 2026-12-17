import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { debounceTime, startWith, switchMap, tap } from 'rxjs';

import { AdminService, AdminUser } from './admin.service';
import { GrantAdminDialog } from './grant-admin-dialog/grant-admin-dialog';

@Component({
  selector: 'app-admin',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './admin.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Admin {
  private readonly admin = inject(AdminService);
  private readonly dialog = inject(MatDialog);

  protected readonly search = new FormControl('', { nonNullable: true });
  protected readonly users = signal<AdminUser[]>([]);
  protected readonly loading = signal(true);
  protected readonly failure = signal('');
  protected readonly granting = signal<number | null>(null);

  constructor() {
    this.search.valueChanges
      .pipe(
        startWith(this.search.value),
        debounceTime(250),
        tap(() => this.loading.set(true)),
        switchMap((query) => this.admin.findUsers(query)),
        takeUntilDestroyed(),
      )
      .subscribe({
        next: (users) => {
          this.users.set(users);
          this.failure.set('');
          this.loading.set(false);
        },
        error: () => {
          this.failure.set("We couldn't load the users.");
          this.loading.set(false);
        },
      });
  }

  protected grant(user: AdminUser): void {
    this.dialog
      .open<GrantAdminDialog, AdminUser, boolean>(GrantAdminDialog, { data: user })
      .afterClosed()
      .subscribe((confirmed) => {
        if (confirmed) {
          this.save(user);
        }
      });
  }

  private save(user: AdminUser): void {
    this.granting.set(user.id);
    this.failure.set('');
    this.admin.grantAdmin(user).subscribe({
      next: (updated) => {
        this.users.update((users) => users.map((u) => (u.id === updated.id ? updated : u)));
        this.granting.set(null);
      },
      error: () => {
        this.failure.set(`We couldn't make ${user.username} an administrator. Please try again.`);
        this.granting.set(null);
      },
    });
  }
}
