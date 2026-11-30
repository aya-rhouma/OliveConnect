import { DatePipe } from '@angular/common';
import { Component, DestroyRef, ElementRef, HostListener, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { switchMap, timer } from 'rxjs';
import { apiErrorMessage } from '../http/api-error';
import { NotificationService } from '../services/notification.service';
import { AppNotification } from '../../shared/models/lot2.models';

/** Rafraîchissement du badge : assez fréquent pour une coopérative, sans surcharger l'API. */
const REFRESH_MS = 60_000;

/** Page à ouvrir pour une notification, selon l'objet concerné. */
const TARGETS: Record<string, string> = {
  harvestRequests: '/collectes/mes-demandes',
  tours: '/collectes/chef-equipe',
  supplies: '/collectes/ressources',
  alerts: '/alertes',
};

/**
 * Cloche de notifications (T44), dans la barre du haut de la coquille : badge des non lues
 * (rafraîchi chaque minute) et panneau des 10 dernières, avec « tout marquer comme lu ».
 */
@Component({
  selector: 'app-notification-bell',
  imports: [DatePipe],
  templateUrl: './notification-bell.component.html',
  styleUrl: './notification-bell.component.css',
})
export class NotificationBell implements OnInit {
  protected readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);
  private readonly host = inject(ElementRef<HTMLElement>);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly open = signal(false);
  protected readonly loading = signal(false);
  protected readonly items = signal<AppNotification[]>([]);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    timer(0, REFRESH_MS)
      .pipe(switchMap(() => this.notifications.refreshUnread()), takeUntilDestroyed(this.destroyRef))
      .subscribe({ error: () => { /* l'intercepteur gère le 401 ; le badge reste à sa dernière valeur */ } });
  }

  protected toggle(): void {
    this.open.update(o => !o);
    if (this.open()) this.load();
  }

  protected openItem(n: AppNotification): void {
    const go = () => {
      this.open.set(false);
      const target = n.entityType ? TARGETS[n.entityType] : undefined;
      if (target) void this.router.navigateByUrl(target);
    };
    if (n.read) return go();
    this.notifications.markAsRead(n.id).subscribe({
      next: updated => {
        this.items.update(list => list.map(i => (i.id === updated.id ? updated : i)));
        go();
      },
      error: e => this.error.set(apiErrorMessage(e)),
    });
  }

  protected markAll(): void {
    this.notifications.markAllAsRead().subscribe({
      next: () => this.items.update(list => list.map(i => ({ ...i, read: true }))),
      error: e => this.error.set(apiErrorMessage(e)),
    });
  }

  /** Ferme le panneau au clic en dehors ou avec Échap. */
  @HostListener('document:click', ['$event'])
  protected onDocumentClick(event: MouseEvent): void {
    if (this.open() && !this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
  }

  @HostListener('document:keydown.escape')
  protected onEscape(): void {
    this.open.set(false);
  }

  private load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.notifications.list(0, 10).subscribe({
      next: page => {
        this.items.set(page.content);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
