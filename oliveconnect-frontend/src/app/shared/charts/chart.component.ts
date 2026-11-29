import { Component, DestroyRef, ElementRef, computed, effect, inject, input, viewChild } from '@angular/core';
import {
  ArcElement, BarController, BarElement, CategoryScale, Chart, ChartConfiguration, DoughnutController,
  Filler, Legend, LineController, LineElement, LinearScale, PieController, PointElement, Title, Tooltip,
} from 'chart.js';
import { chartColor } from './chart-palette';

Chart.register(
  ArcElement, BarController, BarElement, CategoryScale, DoughnutController, Filler, Legend,
  LineController, LineElement, LinearScale, PieController, PointElement, Title, Tooltip,
);
Chart.defaults.font.family = "'DM Sans', 'Segoe UI', sans-serif";
Chart.defaults.color = '#62675a';

export type OcChartType = 'bar' | 'line' | 'pie' | 'doughnut';

/** Une série : un libellé et une valeur par étiquette de l'axe (ou par part pour pie/doughnut). */
export interface ChartSeries {
  label: string;
  data: number[];
  color?: string;
}

/**
 * Graphique Chart.js réutilisable (T46), partagé par le tableau de bord (lot 3) et les statistiques (lot 1).
 * Usage : <app-chart type="bar" [labels]="['A','B']" [series]="[{ label: 'Tonnes', data: [3, 5] }]" />
 */
@Component({
  selector: 'app-chart',
  template: `
    <div class="chart-box">
      <canvas #canvas role="img" [attr.aria-label]="description()"></canvas>
      @if (empty()) {
        <p class="empty">Aucune donnée pour cette période.</p>
      }
    </div>
  `,
  styles: `
    :host { display: block; }
    .chart-box { position: relative; height: var(--chart-height, 280px); }
    .empty { position: absolute; inset: 0; display: grid; place-items: center; margin: 0; background: #fffc; color: #62675a; }
  `,
})
export class ChartComponent {
  readonly type = input.required<OcChartType>();
  readonly labels = input.required<string[]>();
  readonly series = input.required<ChartSeries[]>();
  readonly title = input<string>();
  readonly yTitle = input<string>();
  readonly stacked = input(false);
  /** Texte lu par les lecteurs d'écran. */
  readonly description = input('Graphique');

  protected readonly empty = computed(() => this.series().every(s => s.data.length === 0));

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart: Chart | null = null;

  constructor() {
    const config = computed(() => this.buildConfig());
    effect(() => {
      const cfg = config();
      this.chart?.destroy();
      this.chart = new Chart(this.canvas().nativeElement, cfg);
    });
    inject(DestroyRef).onDestroy(() => this.chart?.destroy());
  }

  private buildConfig(): ChartConfiguration {
    const type = this.type();
    const circular = type === 'pie' || type === 'doughnut';
    const labels = this.labels();

    const datasets = this.series().map((s, i) => {
      const color = s.color ?? chartColor(i);
      if (circular) {
        return {
          label: s.label, data: s.data, borderColor: '#fff', borderWidth: 2,
          backgroundColor: labels.map((_, j) => chartColor(j)),
        };
      }
      return type === 'line'
        ? { label: s.label, data: s.data, borderColor: color, backgroundColor: color, borderWidth: 2, tension: 0.3, fill: false }
        : { label: s.label, data: s.data, backgroundColor: color, borderRadius: 4 };
    });

    const title = this.title();
    const yTitle = this.yTitle();
    const stacked = this.stacked();
    return {
      type,
      data: { labels, datasets },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: circular || datasets.length > 1, position: 'bottom' },
          title: { display: !!title, text: title ?? '', color: '#4b5d23', font: { size: 14, weight: 'bold' } },
        },
        scales: circular ? {} : {
          x: { stacked, grid: { display: false } },
          y: { stacked, beginAtZero: true, title: { display: !!yTitle, text: yTitle ?? '' }, grid: { color: '#e1e4d9' } },
        },
      },
    } as unknown as ChartConfiguration;
  }
}
