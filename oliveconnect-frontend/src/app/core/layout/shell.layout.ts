import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ROLE_LABELS } from '../auth/auth.models';
import { AuthService } from '../auth/auth.service';
import { NAV_ITEMS } from './nav-items';
import { NotificationBell } from './notification-bell.component';

/** Coquille de l'intranet (T40) : barre du haut, menu selon le rôle, zone de contenu. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, NotificationBell],
  templateUrl: './shell.layout.html',
  styleUrl: './shell.layout.css',
})
export class ShellLayout {
  protected readonly auth = inject(AuthService);
  protected readonly router = inject(Router);
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly menuOpen = signal(false);
  protected readonly tourOpen = signal(false);
  protected readonly tourStep = signal(0);
  protected readonly tourSteps = [
    { title: 'Votre accueil', text: 'Cette page rassemble des accès rapides aux outils disponibles pour votre rôle.' },
    { title: 'La navigation', text: 'Le menu vous permet de passer d’un espace à l’autre. Les rubriques affichées dépendent de votre rôle.' },
    { title: 'Une aide toujours disponible', text: 'Ouvrez « Aide » à tout moment pour consulter les conseils de la page où vous vous trouvez.' },
    { title: 'Votre session', text: 'Votre nom et votre rôle sont affichés en haut de page. Pensez à vous déconnecter sur un appareil partagé.' },
  ];

  protected readonly items = computed(() => {
    const role = this.auth.user()?.role;
    return role ? NAV_ITEMS.filter(i => !i.roles || i.roles.includes(role)) : [];
  });

  constructor() {
    const userId = this.auth.user()?.id;
    if (userId && !localStorage.getItem(`oliveconnect.tour.seen.${userId}`)) this.tourOpen.set(true);
  }

  protected nextTourStep(): void {
    if (this.tourStep() < this.tourSteps.length - 1) this.tourStep.update(step => step + 1);
    else this.closeTour();
  }

  protected closeTour(): void {
    const userId = this.auth.user()?.id;
    if (userId) localStorage.setItem(`oliveconnect.tour.seen.${userId}`, 'true');
    this.tourOpen.set(false);
  }
}
