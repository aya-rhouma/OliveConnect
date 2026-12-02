import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface WeatherForecast {
  locationId: string;
  date: string;
  weatherCode: number | null;
  temperatureMaxC: number | null;
  temperatureMinC: number | null;
  precipitationMm: number | null;
  precipitationProbabilityPct: number | null;
  windSpeedMaxKmh: number | null;
  uvIndexMax: number | null;
  sunrise: string | null;
  sunset: string | null;
  currentTemperatureC: number | null;
  apparentTemperatureC: number | null;
  humidityPct: number | null;
  currentPrecipitationMm: number | null;
  cloudCoverPct: number | null;
  pressureMslHpa: number | null;
  currentWindSpeedKmh: number | null;
  currentWindDirectionDeg: number | null;
  currentWindGustsKmh: number | null;
  isDay: boolean | null;
}

export interface WeatherLocation { id: string; latitude: number; longitude: number; }

export interface WeatherImport {
  id: string;
  source: string;
  startedAt: string;
  finishedAt: string | null;
  status: 'RUNNING' | 'SUCCESS' | 'PARTIAL' | 'FAILED';
  readCount: number;
  insertedCount: number;
  updatedCount: number;
  rejectedCount: number;
  errors: string[];
  triggeredBy: string | null;
}

@Injectable({ providedIn: 'root' })
export class WeatherService {
  private readonly http = inject(HttpClient);

  locations(): Observable<WeatherLocation[]> {
    return this.http.get<WeatherLocation[]>('/api/weather/locations');
  }

  forecast(locationId: string, from: string, to: string): Observable<WeatherForecast[]> {
    const params = new HttpParams().set('locationId', locationId).set('from', from).set('to', to);
    return this.http.get<WeatherForecast[]>('/api/weather/forecast', { params });
  }

  imports(): Observable<WeatherImport[]> {
    return this.http.get<WeatherImport[]>('/api/imports', { params: { source: 'OPEN_METEO' } });
  }

  importNow(): Observable<WeatherImport> {
    return this.http.post<WeatherImport>('/api/weather/imports', {});
  }
}
