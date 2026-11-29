import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Resource, ResourceCalendarRow, ResourceCreate, ResourceStatus, ResourceType, ResourceUpdate,
} from '../../shared/models/lot2.models';

/** API des ressources (T25) et de leur calendrier (T37) : /api/resources. */
@Injectable({ providedIn: 'root' })
export class ResourceService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/resources';

  list(type?: ResourceType, status?: ResourceStatus): Observable<Resource[]> {
    let params = new HttpParams();
    if (type) params = params.set('type', type);
    if (status) params = params.set('status', status);
    return this.http.get<Resource[]>(this.base, { params });
  }

  /** Ressources libres à une date (planification d'une tournée). */
  available(date: string, type?: ResourceType): Observable<Resource[]> {
    let params = new HttpParams().set('date', date);
    if (type) params = params.set('type', type);
    return this.http.get<Resource[]>(`${this.base}/available`, { params });
  }

  /** Calendrier de toutes les ressources sur une période (3 mois au plus). */
  calendar(from: string, to: string, type?: ResourceType): Observable<ResourceCalendarRow[]> {
    let params = new HttpParams().set('from', from).set('to', to);
    if (type) params = params.set('type', type);
    return this.http.get<ResourceCalendarRow[]>(`${this.base}/calendar`, { params });
  }

  get(code: string): Observable<Resource> {
    return this.http.get<Resource>(`${this.base}/${code}`);
  }

  create(resource: ResourceCreate): Observable<Resource> {
    return this.http.post<Resource>(this.base, resource);
  }

  /** `version` est celle lue par l'écran : 409 si quelqu'un a modifié la ressource entre-temps. */
  update(code: string, resource: ResourceUpdate): Observable<Resource> {
    return this.http.put<Resource>(`${this.base}/${code}`, resource);
  }

  delete(code: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${code}`);
  }
}
