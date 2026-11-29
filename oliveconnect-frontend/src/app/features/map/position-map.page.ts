import { DecimalPipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { OrchardLeafletMapComponent } from './orchard-leaflet-map.component';
import { OrchardFeature, OrchardFeatureCollection } from './orchard-map.models';
import { OrchardMapService } from './orchard-map.service';

@Component({
  imports: [OrchardLeafletMapComponent, DecimalPipe, FormsModule],
  selector: 'app-position-map-page',
  styleUrl: './position-map.page.css',
  templateUrl: './position-map.page.html',
})
export class PositionMapPage {
  private readonly orchardMap = inject(OrchardMapService);
  private readonly destroyRef = inject(DestroyRef);
  readonly features = signal<OrchardFeature[]>([]);
  readonly loading = signal(true);
  readonly loadError = signal('');
  readonly search = signal('');
  readonly maturityFilter = signal('all');
  readonly selectedCode = signal<string | null>(null);
  readonly visibleFeatures = computed(() => {
    const query = this.search().trim().toLocaleLowerCase('fr');
    return this.features().filter(({ properties: orchard }) => {
      const matchesQuery = !query || [orchard.code, orchard.name, orchard.delegation, orchard.mainVariety ?? '']
        .some(value => value.toLocaleLowerCase('fr').includes(query));
      const filter = this.maturityFilter();
      const matchesMaturity = filter === 'all' || (filter === 'unknown'
        ? orchard.maturityLevel === null || orchard.maturityLevel === undefined
        : orchard.maturityLevel !== null && orchard.maturityLevel !== undefined &&
          (filter === 'low' ? orchard.maturityLevel < 3 : filter === 'medium' ? orchard.maturityLevel >= 3 && orchard.maturityLevel < 5 : orchard.maturityLevel >= 5));
      return matchesQuery && matchesMaturity;
    });
  });
  readonly selectedOrchard = computed(() => this.features().find(f => f.properties.code === this.selectedCode()) ?? null);

  constructor() { this.reload(); }

  reload(): void {
    this.loading.set(true);
    this.loadError.set('');
    this.orchardMap.loadOrchards().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (collection: OrchardFeatureCollection) => {
        this.features.set(collection?.features ?? []);
        this.loading.set(false);
        if (this.selectedCode() && !this.features().some(f => f.properties.code === this.selectedCode())) this.selectedCode.set(null);
      },
      error: () => {
        this.loadError.set('Impossible de charger les vergers. Vérifiez la connexion au serveur puis réessayez.');
        this.loading.set(false);
      },
    });
  }

  selectOrchard(code: string): void { this.selectedCode.set(code); }

  clearFilters(): void { this.search.set(''); this.maturityFilter.set('all'); }
}
