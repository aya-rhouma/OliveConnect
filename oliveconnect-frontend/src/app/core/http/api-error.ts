import { HttpErrorResponse } from '@angular/common/http';
import { ApiProblem } from '../../shared/models/lot2.models';

/**
 * Message lisible pour une erreur d'API, déjà rédigé pour l'utilisateur par le backend :
 * `detail` pour les API du lot 2 (ProblemDetail), `message` pour celles du lot 1 (ErrorResponseDto).
 */
export function apiErrorMessage(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) return 'Erreur inattendue.';
  if (error.status === 0) return 'Serveur injoignable : vérifiez que le backend est démarré.';
  const body = error.error as (Partial<ApiProblem> & { message?: string }) | null;
  if (body && typeof body.detail === 'string' && body.detail) return body.detail;
  if (body && typeof body.message === 'string' && body.message) return body.message;
  switch (error.status) {
    case 400: return 'Données invalides : vérifiez le formulaire.';
    case 401:
      return error.url?.endsWith('/api/auth/login')
        ? 'Identifiants invalides : vérifiez votre adresse e-mail et votre mot de passe.'
        : 'Session expirée : reconnectez-vous.';
    case 403: return "Vous n'avez pas les droits pour cette action.";
    case 404: return 'Élément introuvable.';
    case 409: return "L'élément a changé entre-temps : rechargez la page.";
    default: return `Erreur serveur (${error.status}).`;
  }
}

/** Vrai pour un conflit de version (@Version) : l'écran doit recharger l'élément. */
export function isVersionConflict(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 409
    && (error.error as Partial<ApiProblem> | null)?.title === 'Conflit de version';
}
