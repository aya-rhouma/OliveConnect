import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { StopUpdate, Tour, TourCreate } from '../../shared/models/lot2.models';

/** Pressoir actif proposé comme destination, avec sa capacité disponible. */
export interface PressOption {
  code: string;
  name: string;
  availableCapacityKg: number;
}

/** Chef d'équipe proposé lors de la planification. */
export interface TeamLeader {
  email: string;
  fullName: string;
}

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

  /** Chefs d'équipe actifs (réservé au responsable de collecte). */
  teamLeaders(): Observable<TeamLeader[]> {
    return this.http.get<TeamLeader[]>(`${this.base}/team-leaders`);
  }

  /** Pressoirs actifs (lecture pour le responsable de collecte). */
  presses(): Observable<PressOption[]> {
    return this.http.get<PressOption[]>(`${this.base}/presses`);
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
