import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Alert, AlertCreate, AlertStatus, AlertStatusUpdate, PageResponse } from './alert.models';

/** API des alertes (T33) : /api/alerts. Les plus récentes d'abord. */
@Injectable({ providedIn: 'root' })
export class AlertService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/alerts';

  list(status: AlertStatus | '', page: number, size: number): Observable<PageResponse<Alert>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (status) params = params.set('status', status);
    return this.http.get<PageResponse<Alert>>(this.base, { params });
  }

  create(body: AlertCreate): Observable<Alert> {
    return this.http.post<Alert>(this.base, body);
  }

  updateStatus(ref: string, body: AlertStatusUpdate): Observable<Alert> {
    return this.http.patch<Alert>(`${this.base}/${ref}/status`, body);
  }
}
