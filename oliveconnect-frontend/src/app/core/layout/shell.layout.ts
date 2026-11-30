import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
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
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly menuOpen = signal(false);

  protected readonly items = computed(() => {
    const role = this.auth.user()?.role;
    return role ? NAV_ITEMS.filter(i => !i.roles || i.roles.includes(role)) : [];
  });
}
