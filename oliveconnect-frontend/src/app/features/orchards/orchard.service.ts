import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { FarmerOption, Orchard, OrchardRequest, Variety } from './orchard.models';

/** API des vergers (T27) et des référentiels utiles à l'écran : /api/orchards, /api/varieties, /api/farmers. */
@Injectable({ providedIn: 'root' })
export class OrchardService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/orchards';

  /** Personnel : tous les vergers. Agriculteur : les siens (filtre serveur). */
  list(): Observable<Orchard[]> {
    return this.http.get<Orchard[]>(this.base);
  }

  create(body: OrchardRequest): Observable<Orchard> {
    return this.http.post<Orchard>(this.base, body);
  }

  update(ref: string, body: OrchardRequest): Observable<Orchard> {
    return this.http.put<Orchard>(`${this.base}/${ref}`, body);
  }

  remove(ref: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${ref}`);
  }

  varieties(): Observable<Variety[]> {
    return this.http.get<Variety[]>('/api/varieties');
  }

  /** Liste des agriculteurs (personnel uniquement) ; accepte un tableau ou une page. */
  farmers(): Observable<FarmerOption[]> {
    return this.http.get<unknown>('/api/farmers', { params: { size: 200 } }).pipe(
      map(r => {
        const rows = Array.isArray(r) ? r : ((r as { content?: unknown[] } | null)?.content ?? []);
        return rows.map(row => {
          const f = row as Record<string, unknown>;
          const code = String(f['code'] ?? '');
          const name = String(f['fullName'] ?? f['name'] ?? [f['firstName'], f['lastName']].filter(Boolean).join(' '));
          return { id: String(f['id'] ?? ''), code, label: name ? `${name} (${code})` : code };
        });
      }),
    );
  }
}
