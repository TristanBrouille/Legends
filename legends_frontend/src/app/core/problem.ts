import { HttpErrorResponse } from '@angular/common/http';

/** Message lisible à partir d'une erreur de l'API (ProblemDetail). */
export function problemMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const detail: unknown = error.error?.detail;
    if (error.status >= 400 && error.status < 500 && typeof detail === 'string') {
      return detail;
    }
  }
  return 'Le serveur ne répond pas. Vérifie ta connexion et réessaie.';
}
