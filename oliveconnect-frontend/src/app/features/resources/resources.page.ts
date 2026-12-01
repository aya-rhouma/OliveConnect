import { Component, signal } from '@angular/core';
import { ResourceCalendar } from './resource-calendar.component';
import { ResourcesTab } from './resources-tab.component';
import { SuppliesTab } from './supplies-tab.component';

/**
 * Ressources et approvisionnements (T50), pour le responsable logistique : ressources humaines et
 * matérielles, stocks de filets et de vibreurs, et calendrier des tournées par ressource (T41).
 */
@Component({
  selector: 'app-resources-page',
  imports: [ResourcesTab, SuppliesTab, ResourceCalendar],
  template: `
    <main class="page">
      <h1>Ressources et approvisionnements</h1>
      <p class="intro">Gérez les ouvriers, tracteurs et bennes, ainsi que les stocks de filets et de vibreurs.</p>
      <div class="tabs" role="tablist" aria-label="Rubriques">
        <button type="button" role="tab" [attr.aria-selected]="tab() === 'resources'"
                [class.active]="tab() === 'resources'" (click)="tab.set('resources')">Ressources</button>
        <button type="button" role="tab" [attr.aria-selected]="tab() === 'supplies'"
                [class.active]="tab() === 'supplies'" (click)="tab.set('supplies')">Approvisionnements</button>
        <button type="button" role="tab" [attr.aria-selected]="tab() === 'calendar'"
                [class.active]="tab() === 'calendar'" (click)="tab.set('calendar')">Calendrier</button>
      </div>
      @switch (tab()) {
        @case ('resources') { <app-resources-tab /> }
        @case ('supplies') { <app-supplies-tab /> }
        @case ('calendar') { <app-resource-calendar [days]="14" /> }
      }
    </main>
  `,
  styleUrl: './resources-page.css',
})
export class ResourcesPage {
  protected readonly tab = signal<'resources' | 'supplies' | 'calendar'>('resources');
}
