import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

/**
 * Ajoute « Authorization: Bearer <jeton> » aux appels /api (sauf la connexion elle-même).
 * Une réponse 401 (jeton expiré ou compte désactivé) ramène à l'écran de connexion.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const isApi = req.url.startsWith('/api/');
  const isLogin = req.url === '/api/auth/login';
  const token = isApi && !isLogin ? auth.token : null;

  let request = isApi && environment.apiBaseUrl
    ? req.clone({ url: `${environment.apiBaseUrl}${req.url}` })
    : req;
  if (token) request = request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && isApi && !isLogin) {
        auth.logout(router.url);
      }
      return throwError(() => error);
    }),
  );
};
