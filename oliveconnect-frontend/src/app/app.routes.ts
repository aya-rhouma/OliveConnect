import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'connexion' },
  {
    path: 'connexion',
    title: 'Connexion — OliveConnect',
    loadComponent: () => import('./features/authentication/login.page').then(m => m.LoginPage),
  },
  {
    path: 'carte',
    title: 'Carte des vergers — OliveConnect',
    canActivate: [authGuard, roleGuard('FARMER')],
    loadComponent: () => import('./features/map/position-map.page').then(m => m.PositionMapPage),
  },
  // Lot 2 : collectes et ressources (écrans T44 à T57 à venir)
  {
    path: 'collectes',
    canActivate: [authGuard],
    children: [
      {
        path: '**',
        title: 'Collectes — OliveConnect',
        loadComponent: () => import('./features/collectes/collectes-home.page').then(m => m.CollectesHomePage),
      },
    ],
  },
  { path: '**', redirectTo: 'connexion' },
];
