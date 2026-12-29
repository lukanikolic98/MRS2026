import { Routes } from '@angular/router';

import { adminGuard, authGuard, guestGuard } from './core/auth/auth.guards';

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
    path: 'recipes/new',
    title: 'New recipe | whatscooking',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/recipes/recipe-form/recipe-form').then((m) => m.RecipeForm),
  },
  {
    path: 'recipes/:id/edit',
    title: 'Edit recipe | whatscooking',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/recipes/recipe-form/recipe-form').then((m) => m.RecipeForm),
  },
  {
    path: 'recipes/:id',
    title: 'Recipe | whatscooking',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/recipes/recipe-details/recipe-details').then((m) => m.RecipeDetails),
  },
  {
    path: 'favorites',
    title: 'Favorites | whatscooking',
    canActivate: [authGuard],
    loadComponent: () => import('./features/favorites/favorites').then((m) => m.Favorites),
  },
  {
    path: 'catalog',
    title: 'Catalog | whatscooking',
    canActivate: [authGuard],
    loadComponent: () => import('./features/catalog/catalog').then((m) => m.Catalog),
  },
  {
    path: 'profile',
    title: 'Profile | whatscooking',
    canActivate: [authGuard],
    loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
  },
  {
    path: 'users/:username',
    title: 'Profile | whatscooking',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/profile/user-profile/user-profile').then((m) => m.UserProfile),
  },
  {
    path: 'admin',
    title: 'Admin | whatscooking',
    canActivate: [adminGuard],
    loadComponent: () => import('./features/admin/admin').then((m) => m.Admin),
  },
  {
    path: 'register',
    title: 'Sign up | whatscooking',
    canActivate: [guestGuard],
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
    canActivate: [guestGuard],
    loadComponent: () => import('./core/auth/login/login').then((m) => m.Login),
  },
  {
    path: 'forgot-password',
    title: 'Forgot password | whatscooking',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./core/auth/forgot-password/forgot-password').then((m) => m.ForgotPassword),
  },
  {
    // No guestGuard: someone who is logged in can still follow the emailed link.
    path: 'reset-password',
    title: 'Reset password | whatscooking',
    loadComponent: () =>
      import('./core/auth/reset-password/reset-password').then((m) => m.ResetPassword),
  },
  { path: '**', redirectTo: '' },
];
