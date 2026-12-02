import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive } from '@angular/router';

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
  protected readonly items = signal<readonly NavItem[]>([
    { label: 'Home', icon: 'home', path: '/' },
    { label: 'Recipes', icon: 'menu_book', path: '/recipes' },
    { label: 'Favorites', icon: 'favorite', path: '/favorites' },
    { label: 'Profile', icon: 'person', path: '/profile' },
  ]);
}
