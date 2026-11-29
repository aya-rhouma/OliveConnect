import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ROLE_LABELS } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';

/**
 * Accueil provisoire de l'espace « Collectes et ressources » (lot 2), en attendant la coquille
 * de l'intranet (T40) et les écrans T44 à T57. Permet de vérifier la connexion de bout en bout.
 */
@Component({
  selector: 'app-collectes-home',
  imports: [RouterLink],
  template: `
    <main class="home">
      @if (auth.user(); as user) {
        <h1>Bonjour {{ user.fullName }}</h1>
        <p>Connecté en tant que <strong>{{ roleLabels[user.role] }}</strong> ({{ user.email }}).</p>
        @if (user.role === 'FARMER') {
          <a class="map-link" routerLink="/carte">Ouvrir la carte des vergers</a>
        }
        @if (user.role !== 'FARMER') {
          <a class="map-link" routerLink="/pesees">Saisir une pesée</a>
        }
        <p class="hint">Accédez aux outils de suivi des collectes et des pesées.</p>
        <button type="button" (click)="auth.logout()">Se déconnecter</button>
      }
    </main>
  `,
  styles: `
    .home { max-width: 640px; margin: 48px auto; padding: 0 16px; }
    h1 { color: #4b5d23; }
    .hint { color: #6b6b6b; }
    .map-link { display: inline-block; margin: 8px 0 16px; padding: 10px 14px; border: 1px solid #c9d0a8; border-radius: 8px; background: #f7f9ef; color: #4b5d23; font-weight: 600; }
    button { padding: 8px 14px; border: 1px solid #4b5d23; border-radius: 8px; background: #fff;
             color: #4b5d23; font: inherit; cursor: pointer; }
  `,
})
export class CollectesHomePage {
  protected readonly auth = inject(AuthService);
  protected readonly roleLabels = ROLE_LABELS;
}
