import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Press } from '../../shared/models/lot2.models';

export interface PressCapacity extends Press {
  location: { type: 'Point'; coordinates: number[] };
  capacityKg: number;
  availableCapacityKg: number;
  openingHours: { openAt: string; closeAt: string } | null;
  updatedAt: string | null;
  dataOrigin: string;
}

@Injectable({ providedIn: 'root' })
export class PressService {
  private readonly http = inject(HttpClient);
  list(status?: Press['status']): Observable<Press[]> {
    return this.http.get<Press[]>('/api/presses', { params: status ? { status } : {} });
  }

  listCapacity(): Observable<PressCapacity[]> {
    return this.http.get<PressCapacity[]>('/api/presses');
  }

  updateAvailableCapacity(code: string, availableCapacityKg: number): Observable<PressCapacity> {
    return this.http.patch<PressCapacity>(`/api/presses/${encodeURIComponent(code)}/available-capacity`, {
      availableCapacityKg,
    });
  }
}
