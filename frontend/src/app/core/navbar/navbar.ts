import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';

import { AuthService } from '../auth/auth.service';

interface NavItem {
  label: string;
  icon: string;
  path: string;
}

@Component({
  selector: 'app-navbar',
  imports: [MatButtonModule, MatIconModule, MatToolbarModule, RouterLink, RouterLinkActive],
  templateUrl: './navbar.html',
  styleUrl: './navbar.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Navbar {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly user = this.auth.currentUser;

  protected readonly items = computed<readonly NavItem[]>(() => [
    { label: 'Home', icon: 'home', path: '/' },
    { label: 'Recipes', icon: 'menu_book', path: '/recipes' },
    { label: 'Favorites', icon: 'favorite', path: '/favorites' },
    { label: 'Profile', icon: 'person', path: '/profile' },
    // Only administrators see this entry.
    ...(this.auth.isAdmin()
      ? [{ label: 'Admin', icon: 'admin_panel_settings', path: '/admin' }]
      : []),
  ]);

  protected logout(): void {
    // Replacing the current entry keeps the page being left out of the history.
    const leave = () => this.router.navigateByUrl('/login', { replaceUrl: true });
    this.auth.logout().subscribe({ next: leave, error: leave });
  }
}
