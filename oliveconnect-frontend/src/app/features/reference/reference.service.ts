import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AgricultureStatistic, ImportJob, StatisticFilters, VarietyDetail } from './reference.models';

/** Données de l'écran Référentiels (T54) : variétés, statistiques agricoles et suivi des imports. */
@Injectable({ providedIn: 'root' })
export class ReferenceService {
  private readonly http = inject(HttpClient);

  varieties(): Observable<VarietyDetail[]> {
    return this.http.get<VarietyDetail[]>('/api/varieties');
  }

  statisticFilters(): Observable<StatisticFilters> {
    return this.http.get<StatisticFilters>('/api/agriculture-statistics/filters');
  }

  statistics(indicator: string, territory: string): Observable<AgricultureStatistic[]> {
    const params = new HttpParams().set('indicator', indicator).set('territory', territory);
    return this.http.get<AgricultureStatistic[]>('/api/agriculture-statistics', { params });
  }

  imports(): Observable<ImportJob[]> {
    return this.http.get<ImportJob[]>('/api/imports');
  }
}
