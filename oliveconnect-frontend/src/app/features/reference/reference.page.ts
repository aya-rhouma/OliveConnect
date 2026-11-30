import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { apiErrorMessage } from '../../core/http/api-error';
import { ChartComponent, ChartSeries } from '../../shared/charts/chart.component';
import {
  AgricultureStatistic, describeRange, IMPORT_STATUS_LABELS, ImportJob, USAGE_LABELS, VarietyDetail,
} from './reference.models';
import { ReferenceService } from './reference.service';

type TabKey = 'varieties' | 'stats' | 'imports';

/** Référentiels, statistiques agricoles et suivi des imports (T54). */
@Component({
  selector: 'app-reference-page',
  imports: [DatePipe, DecimalPipe, ChartComponent],
  templateUrl: './reference.page.html',
  styleUrl: './reference.page.css',
})
export class ReferencePage implements OnInit {
  private readonly api = inject(ReferenceService);

  protected readonly tabs: { key: TabKey; label: string }[] = [
    { key: 'varieties', label: 'Variétés' },
    { key: 'stats', label: 'Statistiques agricoles' },
    { key: 'imports', label: 'Suivi des imports' },
  ];
  protected readonly usageLabels = USAGE_LABELS;
  protected readonly importLabels = IMPORT_STATUS_LABELS;
  protected readonly describe = describeRange;

  protected readonly tab = signal<TabKey>('varieties');
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly varieties = signal<VarietyDetail[]>([]);
  protected readonly indicators = signal<string[]>([]);
  protected readonly territories = signal<string[]>([]);
  protected readonly indicator = signal('');
  protected readonly territory = signal('');
  protected readonly rows = signal<AgricultureStatistic[]>([]);
  protected readonly jobs = signal<ImportJob[]>([]);
  protected readonly expandedJob = signal<string | null>(null);

  protected readonly unit = computed(() => this.rows()[0]?.unit ?? '');
  protected readonly chartLabels = computed(() => this.rows().map(r => String(r.year)));
  protected readonly chartSeries = computed<ChartSeries[]>(() => [
    { label: this.indicator() || 'Valeur', data: this.rows().map(r => r.value) },
  ]);

  ngOnInit(): void {
    this.loadVarieties();
  }

  protected select(key: TabKey): void {
    this.tab.set(key);
    this.error.set(null);
    if (key === 'varieties' && this.varieties().length === 0) this.loadVarieties();
    if (key === 'stats' && this.indicators().length === 0) this.loadFilters();
    if (key === 'imports') this.loadJobs();
  }

  protected onIndicator(value: string): void {
    this.indicator.set(value);
    this.loadStatistics();
  }

  protected onTerritory(value: string): void {
    this.territory.set(value);
    this.loadStatistics();
  }

  protected toggleJob(id: string): void {
    this.expandedJob.update(c => (c === id ? null : id));
  }

  protected loadJobs(): void {
    this.run(this.api.imports(), list =>
      this.jobs.set([...list].sort((a, b) => b.startedAt.localeCompare(a.startedAt))));
  }

  private loadVarieties(): void {
    this.run(this.api.varieties(), list => this.varieties.set(list));
  }

  private loadFilters(): void {
    this.run(this.api.statisticFilters(), f => {
      this.indicators.set(f.indicators);
      this.territories.set(f.territories);
      this.indicator.set(f.indicators[0] ?? '');
      this.territory.set(f.territories[0] ?? '');
      this.loadStatistics();
    });
  }

  private loadStatistics(): void {
    if (!this.indicator() || !this.territory()) {
      this.rows.set([]);
      return;
    }
    this.run(this.api.statistics(this.indicator(), this.territory()), list => this.rows.set(list));
  }

  private run<T>(source: import('rxjs').Observable<T>, done: (value: T) => void): void {
    this.loading.set(true);
    this.error.set(null);
    source.subscribe({
      next: value => {
        done(value);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
