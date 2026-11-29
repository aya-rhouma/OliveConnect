import { Component, signal } from '@angular/core';
import { ChartComponent } from '../../shared/charts/chart.component';
import { DateRange, DateRangeFilterComponent, lastDays } from '../../shared/charts/date-range-filter.component';

/** Page TEMPORAIRE de vérification de T46 (données fictives). À supprimer quand T54 utilise les composants. */
@Component({
  selector: 'app-charts-demo',
  imports: [ChartComponent, DateRangeFilterComponent],
  template: `
    <section class="page">
      <h1>Démonstration des graphiques</h1>
      <p class="intro">Page de vérification des composants, avec des données fictives.</p>

      <app-date-range-filter [(value)]="range" />
      <p class="period">Période choisie : {{ range().from }} au {{ range().to }}</p>

      <div class="grid">
        <article class="card">
          <app-chart type="bar" title="Surface par variété" yTitle="Hectares" description="Surface par variété d'olivier"
            [labels]="varieties" [series]="[{ label: 'Hectares', data: [42, 18, 11, 6] }]" />
        </article>
        <article class="card">
          <app-chart type="line" title="Collecte par semaine" yTitle="Tonnes" description="Tonnes collectées par semaine"
            [labels]="['S1', 'S2', 'S3', 'S4']"
            [series]="[{ label: 'Cette saison', data: [12, 19, 27, 24] }, { label: 'Saison précédente', data: [9, 14, 20, 22] }]" />
        </article>
        <article class="card">
          <app-chart type="doughnut" title="Répartition des alertes" description="Alertes par statut"
            [labels]="['Ouverte', 'En cours', 'Résolue']" [series]="[{ label: 'Alertes', data: [5, 3, 12] }]" />
        </article>
        <article class="card">
          <app-chart type="bar" title="Sans donnée" description="Exemple de graphique vide"
            [labels]="[]" [series]="[{ label: 'Vide', data: [] }]" />
        </article>
      </div>
    </section>
  `,
  styles: `
    .period { color: #62675a; }
    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 18px; margin-top: 12px; }
  `,
})
export class ChartsDemoPage {
  protected readonly range = signal<DateRange>(lastDays(30));
  protected readonly varieties = ['Chemlali', 'Chétoui', 'Oueslati', 'Arbequina'];
}
