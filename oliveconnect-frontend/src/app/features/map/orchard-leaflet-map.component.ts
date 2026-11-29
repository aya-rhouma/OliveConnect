import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, ViewChild } from '@angular/core';
import { LeafletApi, LeafletMap } from '../../shared/position-map/position-map.component';
import { OrchardFeature } from './orchard-map.models';

@Component({
  selector: 'app-orchard-leaflet-map',
  standalone: true,
  template: '<div #mapHost class="leaflet-host" role="application" aria-label="Carte interactive des vergers de Sfax"></div>',
  styles: [':host{display:block;width:100%;height:100%;min-height:350px}.leaflet-host{width:100%;height:100%;min-height:350px;background:#e8eee5}.map-unavailable{display:grid;place-items:center;padding:24px;color:#62675a;text-align:center}'],
})
export class OrchardLeafletMapComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() features: OrchardFeature[] = [];
  @Input() selectedCode: string | null = null;
  @Output() readonly orchardSelected = new EventEmitter<string>();
  @ViewChild('mapHost', { static: true }) private mapHost!: ElementRef<HTMLDivElement>;
  private map?: LeafletMap;
  private markers: ReturnType<LeafletApi['circleMarker']>[] = [];

  ngAfterViewInit(): void {
    const leaflet = window.L;
    if (!leaflet) {
      this.mapHost.nativeElement.classList.add('map-unavailable');
      this.mapHost.nativeElement.textContent = 'La carte ne peut pas être chargée. Vérifiez votre connexion Internet.';
      return;
    }
    this.map = leaflet.map(this.mapHost.nativeElement, { zoomControl: true, scrollWheelZoom: true }).setView([34.7406, 10.7603], 10);
    leaflet.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
    }).addTo(this.map);
    this.drawFeatures();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['features'] || changes['selectedCode']) this.drawFeatures();
  }

  ngOnDestroy(): void { this.map?.remove(); }

  private drawFeatures(): void {
    if (!this.map || !window.L) return;
    this.markers.forEach(marker => marker.remove());
    this.markers = [];
    const bounds: [number, number][] = [];
    for (const feature of this.features) {
      const [lng, lat] = feature.geometry.coordinates;
      if (!Number.isFinite(lat) || !Number.isFinite(lng)) continue;
      bounds.push([lat, lng]);
      const selected = feature.properties.code === this.selectedCode;
      const marker = window.L.circleMarker([lat, lng], {
        radius: selected ? 10 : 7,
        color: selected ? '#fff' : '#36511f',
        weight: selected ? 3 : 2,
        fillColor: this.maturityColor(feature.properties.maturityLevel),
        fillOpacity: 0.9,
      }).addTo(this.map);
      this.markers.push(marker);
      marker.bindPopup(`<strong>${this.escape(feature.properties.name)}</strong><br>${this.escape(feature.properties.code)} · ${this.escape(feature.properties.delegation)}`);
      marker.on('click', () => this.orchardSelected.emit(feature.properties.code));
    }
    if (bounds.length > 1) this.map.fitBounds(bounds);
    else if (bounds.length === 1) this.map.setView(bounds[0], 13);
    else this.map.setView([34.7406, 10.7603], 10);
  }

  private maturityColor(level: number | null): string {
    if (level === null || level === undefined) return '#6b7280';
    if (level < 3) return '#5c8d42';
    if (level < 5) return '#d69b25';
    return '#a64d32';
  }

  private escape(value: string): string {
    return value.replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char] ?? char);
  }
}
