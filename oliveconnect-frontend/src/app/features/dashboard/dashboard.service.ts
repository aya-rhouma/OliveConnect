import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

/** Indicateurs exposés par GET /api/dashboard (agrégats globaux). */
export interface DashboardIndicators {
  harvestRequestCount: number;
  pendingHarvestRequestCount: number;
  completedHarvestRequestCount: number;
  estimatedHarvestKg: number;
  tourCount: number;
  activeTourCount: number;
  completedTourCount: number;
  weighingCount: number;
  netWeightKg: number;
  openAlertCount: number;
}

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  indicators(): Observable<DashboardIndicators> {
    return this.http.get<DashboardIndicators>('/api/dashboard');
  }
}
