import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Quality, Weighing, WeighingCreate, WeighingOptions } from '../../shared/models/lot2.models';

@Injectable({ providedIn: 'root' })
export class WeighingService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/weighings';

  create(payload: WeighingCreate): Observable<Weighing> {
    return this.http.post<Weighing>(this.base, payload);
  }

  mine(): Observable<Weighing[]> {
    return this.http.get<Weighing[]>(`${this.base}/mine`);
  }

  options(): Observable<WeighingOptions> {
    return this.http.get<WeighingOptions>(`${this.base}/options`);
  }
}

export const QUALITY_LABELS: Record<Quality, string> = { A: 'A — Premium', B: 'B — Standard', C: 'C — À trier' };
