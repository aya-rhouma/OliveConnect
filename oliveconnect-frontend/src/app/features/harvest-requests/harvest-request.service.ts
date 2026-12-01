import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  HarvestRequest, HarvestRequestCreate, HarvestRequestStatus, Page, StatusChangeRequest,
} from '../../shared/models/lot2.models';

/** Verger proposé dans le formulaire de déclaration (sous-ensemble de l'OrchardDto du lot 1). */
export interface OrchardOption {
  code: string;
  name: string;
  delegation: string;
}

/** Compteurs affichés au-dessus de la file du responsable. */
export interface QueueCounts {
  declared: number;
  validated: number;
  urgent: number;
}

/** API des demandes de récolte (T28) : /api/harvest-requests. */
@Injectable({ providedIn: 'root' })
export class HarvestRequestService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/harvest-requests';

  /** Vergers de l'agriculteur connecté (API du lot 1, filtrée par farmerId côté serveur). */
  myOrchards(): Observable<OrchardOption[]> {
    return this.http.get<OrchardOption[]>('/api/orchards');
  }

  /** Déclaration par l'agriculteur connecté (écran T44). */
  declare(request: HarvestRequestCreate): Observable<HarvestRequest> {
    return this.http.post<HarvestRequest>(this.base, request);
  }

  /** Demandes de l'agriculteur connecté, les plus récentes d'abord. */
  mine(page = 0, size = 20): Observable<Page<HarvestRequest>> {
    return this.http.get<Page<HarvestRequest>>(`${this.base}/mine`, { params: { page, size } });
  }

  /** File du responsable de collecte (écran T48), paginée et triée par priorité puis date souhaitée. */
  queue(statuses: HarvestRequestStatus[] = [], page = 0, size = 50): Observable<Page<HarvestRequest>> {
    let params = new HttpParams().set('page', page).set('size', size);
    for (const s of statuses) params = params.append('status', s);
    return this.http.get<Page<HarvestRequest>>(`${this.base}/queue`, { params });
  }

  /** Compteurs de toute la file (pas seulement la page affichée). */
  queueCounts(): Observable<QueueCounts> {
    return this.http.get<QueueCounts>(`${this.base}/queue/counts`);
  }

  get(code: string): Observable<HarvestRequest> {
    return this.http.get<HarvestRequest>(`${this.base}/${code}`);
  }

  changeStatus(code: string, change: StatusChangeRequest): Observable<HarvestRequest> {
    return this.http.patch<HarvestRequest>(`${this.base}/${code}/status`, change);
  }
}
