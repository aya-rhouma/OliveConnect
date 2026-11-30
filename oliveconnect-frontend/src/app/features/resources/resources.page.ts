import { Component, signal } from '@angular/core';
import { ResourcesTab } from './resources-tab.component';
import { SuppliesTab } from './supplies-tab.component';

/**
 * Ressources et approvisionnements (T50), pour le responsable logistique : ressources humaines et
 * matérielles d'un côté, stocks de filets et de vibreurs de l'autre.
 */
@Component({
  selector: 'app-resources-page',
  imports: [ResourcesTab, SuppliesTab],
  template: `
    <main class="page">
      <h1>Ressources et approvisionnements</h1>
      <p class="intro">Gérez les ouvriers, tracteurs et bennes, ainsi que les stocks de filets et de vibreurs.</p>
      <div class="tabs" role="tablist" aria-label="Rubriques">
        <button type="button" role="tab" [attr.aria-selected]="tab() === 'resources'"
                [class.active]="tab() === 'resources'" (click)="tab.set('resources')">Ressources</button>
        <button type="button" role="tab" [attr.aria-selected]="tab() === 'supplies'"
                [class.active]="tab() === 'supplies'" (click)="tab.set('supplies')">Approvisionnements</button>
      </div>
      @if (tab() === 'resources') {
        <app-resources-tab />
      } @else {
        <app-supplies-tab />
      }
    </main>
  `,
  styleUrl: './resources-page.css',
})
export class ResourcesPage {
  protected readonly tab = signal<'resources' | 'supplies'>('resources');
}
