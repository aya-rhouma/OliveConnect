import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AppNotification, Page } from '../../shared/models/lot2.models';

/**
 * Notifications de l'utilisateur connecté (T22) : /api/notifications.
 * Le compteur de non lues est partagé par toute l'application (badge de la cloche).
 */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/notifications';

  /** Nombre de notifications non lues, mis à jour après chaque appel. */
  readonly unread = signal(0);

  refreshUnread(): Observable<{ unread: number }> {
    return this.http.get<{ unread: number }>(`${this.base}/unread-count`)
      .pipe(tap(r => this.unread.set(r.unread)));
  }

  list(page = 0, size = 10): Observable<Page<AppNotification>> {
    return this.http.get<Page<AppNotification>>(this.base, { params: { page, size } });
  }

  markAsRead(id: string): Observable<AppNotification> {
    return this.http.patch<AppNotification>(`${this.base}/${id}/read`, {})
      .pipe(tap(() => this.unread.update(n => Math.max(0, n - 1))));
  }

  markAllAsRead(): Observable<{ updated: number }> {
    return this.http.patch<{ updated: number }>(`${this.base}/read-all`, {})
      .pipe(tap(() => this.unread.set(0)));
  }
}
