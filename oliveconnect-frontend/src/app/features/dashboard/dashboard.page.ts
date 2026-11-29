import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ChartComponent } from '../../shared/charts/chart.component';
import { DashboardIndicators, DashboardService } from './dashboard.service';

@Component({
  selector: 'app-dashboard',
  imports: [ChartComponent, DecimalPipe],
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.css',
})
export class DashboardPage {
  private readonly dashboard = inject(DashboardService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly indicators = signal<DashboardIndicators | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly harvestLabels = ['En attente', 'Terminées'];
  protected readonly harvestSeries = computed(() => {
    const data = this.indicators();
    return [{ label: 'Demandes', data: data ? [data.pendingHarvestRequestCount, data.completedHarvestRequestCount] : [] }];
  });
  protected readonly tourLabels = ['En cours', 'Terminées'];
  protected readonly tourSeries = computed(() => {
    const data = this.indicators();
    return [{ label: 'Tournées', data: data ? [data.activeTourCount, data.completedTourCount] : [] }];
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.dashboard.indicators().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: data => {
        this.indicators.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Les indicateurs ne sont pas disponibles. Vérifiez votre connexion puis réessayez.');
        this.loading.set(false);
      },
    });
  }
}
