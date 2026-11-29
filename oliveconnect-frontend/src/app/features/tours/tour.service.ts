import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { StopUpdate, Tour, TourCreate } from '../../shared/models/lot2.models';

/** API des tournées (T34) : /api/tours. */
@Injectable({ providedIn: 'root' })
export class TourService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/tours';

  /** Planifie une tournée ; l'ordre de `requestCodes` est l'ordre de passage. */
  create(tour: TourCreate): Observable<Tour> {
    return this.http.post<Tour>(this.base, tour);
  }

  /** Tournées d'une période (3 mois au plus). */
  list(from: string, to: string): Observable<Tour[]> {
    return this.http.get<Tour[]>(this.base, { params: { from, to } });
  }

  get(code: string): Observable<Tour> {
    return this.http.get<Tour>(`${this.base}/${code}`);
  }

  start(code: string): Observable<Tour> {
    return this.http.post<Tour>(`${this.base}/${code}/start`, {});
  }

  /** Compte rendu d'un arrêt par le chef d'équipe (vue T57). */
  recordStop(code: string, order: number, update: StopUpdate): Observable<Tour> {
    return this.http.patch<Tour>(`${this.base}/${code}/stops/${order}`, update);
  }

  complete(code: string): Observable<Tour> {
    return this.http.post<Tour>(`${this.base}/${code}/complete`, {});
  }

  cancel(code: string): Observable<Tour> {
    return this.http.post<Tour>(`${this.base}/${code}/cancel`, {});
  }
}
