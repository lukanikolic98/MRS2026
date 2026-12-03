import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    title: 'Home | whatscooking',
    loadComponent: () => import('./features/home/home').then((m) => m.Home),
  },
  {
    path: 'recipes',
    title: 'Recipes | whatscooking',
    loadComponent: () => import('./features/recipes/recipes').then((m) => m.Recipes),
  },
  {
    path: 'favorites',
    title: 'Favorites | whatscooking',
    loadComponent: () => import('./features/favorites/favorites').then((m) => m.Favorites),
  },
  {
    path: 'profile',
    title: 'Profile | whatscooking',
    loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
  },
  {
    path: 'register',
    title: 'Sign up | whatscooking',
    loadComponent: () => import('./core/auth/register/register').then((m) => m.Register),
  },
  {
    path: 'activate',
    title: 'Activate account | whatscooking',
    loadComponent: () => import('./core/auth/activate/activate').then((m) => m.Activate),
  },
  {
    path: 'login',
    title: 'Log in | whatscooking',
    loadComponent: () => import('./core/auth/login/login').then((m) => m.Login),
  },
  { path: '**', redirectTo: '' },
];
