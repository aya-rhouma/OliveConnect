import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from './auth.models';
import { AuthService } from './auth.service';

/** Page réservée aux utilisateurs connectés ; sinon, connexion puis retour à la page demandée. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.isLoggedIn() && auth.token) return true;
  return inject(Router).createUrlTree(['/connexion'], { queryParams: { retour: state.url } });
};

/** Évite d'afficher le formulaire de connexion dans un onglet déjà authentifié. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isLoggedIn() && auth.token
    ? inject(Router).parseUrl(auth.homeUrl())
    : true;
};

/**
 * Page réservée à certains rôles (le backend vérifie aussi les droits : ce garde évite seulement
 * d'afficher un écran qui ne renverrait que des 403). Usage : canActivate: [authGuard, roleGuard('FARMER')].
 */
export function roleGuard(...roles: Role[]): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    return auth.hasRole(...roles) ? true : inject(Router).parseUrl(auth.homeUrl());
  };
}
