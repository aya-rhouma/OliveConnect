import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Supply, SupplyCreate, SupplyMovement, SupplyUpdate } from '../../shared/models/lot2.models';

/** API des approvisionnements en filets et vibreurs (T31) : /api/supplies. */
@Injectable({ providedIn: 'root' })
export class SupplyService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/supplies';

  list(): Observable<Supply[]> {
    return this.http.get<Supply[]>(this.base);
  }

  lowStock(): Observable<Supply[]> {
    return this.http.get<Supply[]>(`${this.base}/low-stock`);
  }

  get(code: string): Observable<Supply> {
    return this.http.get<Supply>(`${this.base}/${code}`);
  }

  create(supply: SupplyCreate): Observable<Supply> {
    return this.http.post<Supply>(this.base, supply);
  }

  update(code: string, supply: SupplyUpdate): Observable<Supply> {
    return this.http.put<Supply>(`${this.base}/${code}`, supply);
  }

  /** Approvisionnement (IN, fournisseur facultatif) ou sortie pour une tournée (OUT, tourCode obligatoire). */
  addMovement(code: string, movement: SupplyMovement): Observable<Supply> {
    return this.http.post<Supply>(`${this.base}/${code}/movements`, movement);
  }
}
