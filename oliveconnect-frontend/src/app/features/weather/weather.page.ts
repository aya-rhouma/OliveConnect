import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';
import { OrchardService } from '../orchards/orchard.service';
import { Orchard, readPoint } from '../orchards/orchard.models';
import { WeatherForecast, WeatherImport, WeatherLocation, WeatherService } from './weather.service';

@Component({
  selector: 'app-weather-page',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './weather.page.html',
  styleUrl: './weather.page.css',
})
export class WeatherPage implements OnInit {
  private readonly weatherApi = inject(WeatherService);
  private readonly orchardApi = inject(OrchardService);
  private readonly auth = inject(AuthService);

  protected readonly isAdmin = computed(() => this.auth.hasRole('ADMIN'));
  protected readonly isFarmer = computed(() => this.auth.hasRole('FARMER'));
  protected readonly orchards = signal<Orchard[]>([]);
  protected readonly forecasts = signal<Record<string, WeatherForecast[]>>({});
  protected readonly locations = signal<WeatherLocation[]>([]);
  protected readonly imports = signal<WeatherImport[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly apiUnavailable = signal(false);
  protected readonly selected = signal<string | null>(null);
  protected readonly importing = signal(false);
  protected readonly selectedOrchard = computed(() =>
    this.orchards().find(o => o.code === this.selected()) ?? this.orchards()[0] ?? null);

  ngOnInit(): void {
    if (this.isAdmin()) {
      this.loadImports();
      return;
    }
    forkJoin({ orchards: this.orchardApi.list(), locations: this.weatherApi.locations() }).subscribe({
      next: ({ orchards, locations }) => {
        this.orchards.set(orchards);
        this.locations.set(locations);
        const locationIds = [...new Set(orchards.map(o => this.nearestLocation(o)).filter((l): l is WeatherLocation => !!l).map(l => l.id))];
        if (!locationIds.length) { this.loading.set(false); return; }
        const from = this.dateString(new Date());
        const until = new Date(); until.setDate(until.getDate() + 6);
        forkJoin(locationIds.map(id => this.weatherApi.forecast(id, from, this.dateString(until)).pipe(
          catchError(e => { if (e instanceof HttpErrorResponse && e.status === 404) this.apiUnavailable.set(true); else this.error.set(apiErrorMessage(e)); return of([] as WeatherForecast[]); }),
        ))).subscribe(rows => {
          this.forecasts.set(Object.fromEntries(locationIds.map((id, i) => [id, rows[i]])));
          this.loading.set(false);
        });
      },
      error: e => { if (e instanceof HttpErrorResponse && e.status === 404) this.apiUnavailable.set(true); else this.error.set(apiErrorMessage(e)); this.loading.set(false); },
    });
  }

  protected nearestLocation(orchard: Orchard): WeatherLocation | undefined {
    const point = readPoint(orchard.location);
    if (!point) return undefined;
    return this.locations().reduce<WeatherLocation | undefined>((best, location) => {
      const distance = (location.latitude - point.lat) ** 2 + (location.longitude - point.lng) ** 2;
      if (!best) return location;
      const bestDistance = (best.latitude - point.lat) ** 2 + (best.longitude - point.lng) ** 2;
      return distance < bestDistance ? location : best;
    }, undefined);
  }

  protected forecastFor(orchard: Orchard): WeatherForecast[] {
    const location = this.nearestLocation(orchard);
    return location ? this.forecasts()[location.id] ?? [] : [];
  }

  protected selectOrchard(code: string): void { this.selected.set(code); }

  protected today(orchard: Orchard): WeatherForecast | undefined { return this.forecastFor(orchard)[0]; }

  protected weatherLabel(code: number | null): string {
    if (code === null) return 'Conditions météo';
    if (code === 0) return 'Ciel dégagé';
    if ([1, 2].includes(code)) return 'Partiellement nuageux';
    if (code === 3) return 'Couvert';
    if ([45, 48].includes(code)) return 'Brouillard';
    if ([51, 53, 55, 56, 57].includes(code)) return 'Bruine';
    if ([61, 63, 65, 66, 67, 80, 81, 82].includes(code)) return 'Pluie';
    if ([71, 73, 75, 77, 85, 86].includes(code)) return 'Neige';
    if ([95, 96, 99].includes(code)) return 'Orage';
    return 'Variable';
  }

  protected dateString(date: Date): string {
    const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
    return local.toISOString().slice(0, 10);
  }

  protected loadImports(): void {
    this.loading.set(true);
    this.error.set(null);
    this.weatherApi.imports().subscribe({
      next: jobs => { this.imports.set(jobs); this.loading.set(false); },
      error: e => { this.error.set(apiErrorMessage(e)); this.loading.set(false); },
    });
  }

  protected importNow(): void {
    this.importing.set(true);
    this.error.set(null);
    this.weatherApi.importNow().subscribe({
      next: () => { this.importing.set(false); this.loadImports(); },
      error: e => { this.importing.set(false); this.error.set(apiErrorMessage(e)); },
    });
  }

  protected statusLabel(status: WeatherImport['status']): string {
    return ({ RUNNING: 'En cours', SUCCESS: 'Réussi', PARTIAL: 'Partiel', FAILED: 'Échec' })[status];
  }

  protected toggle(id: string): void { this.selected.update(current => current === id ? null : id); }
}
