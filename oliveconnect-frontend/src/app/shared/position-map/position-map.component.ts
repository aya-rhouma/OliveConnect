import { AfterViewInit, Component, ElementRef, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, ViewChild } from '@angular/core';

export interface MapPosition {
  lat: number;
  lng: number;
}

export interface LeafletMap {
  setView(center: [number, number], zoom: number): LeafletMap;
  fitBounds(bounds: [number, number][]): LeafletMap;
  on(event: string, handler: (event: { latlng: MapPosition }) => void): LeafletMap;
  remove(): void;
}

export interface LeafletMarker {
  setLatLng(position: [number, number]): LeafletMarker;
  addTo(map: LeafletMap): LeafletMarker;
  bindPopup(content: string): LeafletMarker;
  on(event: string, handler: (event: { latlng: MapPosition }) => void): LeafletMarker;
  remove(): LeafletMarker;
}

export interface LeafletApi {
  map(element: HTMLElement, options: Record<string, unknown>): LeafletMap;
  tileLayer(url: string, options: Record<string, unknown>): { addTo(map: LeafletMap): unknown };
  marker(position: [number, number], options: Record<string, unknown>): LeafletMarker;
  circleMarker(position: [number, number], options: Record<string, unknown>): LeafletMarker;
}

declare global {
  interface Window { L?: LeafletApi; }
}

@Component({
  selector: 'app-position-map',
  standalone: true,
  template: '<div #mapHost class="leaflet-host" role="application" aria-label="Carte interactive. Cliquez pour choisir une position."></div>',
  styles: [':host{display:block;width:100%;height:100%;min-height:350px}.leaflet-host{width:100%;height:100%;min-height:350px;background:#e8eee5}'],
})
export class PositionMapComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() position: MapPosition = { lat: 34.7406, lng: 10.7603 };
  @Output() readonly positionChange = new EventEmitter<MapPosition>();
  @Output() readonly positionConfirmed = new EventEmitter<MapPosition>();
  @ViewChild('mapHost', { static: true }) private mapHost!: ElementRef<HTMLDivElement>;
  private map?: LeafletMap;
  private marker?: LeafletMarker;
  private lastEmitted?: MapPosition;

  ngAfterViewInit(): void {
    const leaflet = window.L;
    if (!leaflet) {
      this.mapHost.nativeElement.classList.add('map-unavailable');
      this.mapHost.nativeElement.setAttribute('aria-label', 'La carte est indisponible. Vérifiez votre connexion.');
      return;
    }
    this.map = leaflet.map(this.mapHost.nativeElement, { zoomControl: true, scrollWheelZoom: true }).setView([this.position.lat, this.position.lng], 12);
    leaflet.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
    }).addTo(this.map);
    this.marker = leaflet.marker([this.position.lat, this.position.lng], { draggable: true, title: 'Position de la parcelle' }).addTo(this.map);
    this.map.on('click', ({ latlng }) => this.setPosition(latlng));
    // Dragging is wired through Leaflet's marker event API when a draggable marker is enabled.
    const markerWithEvents = this.marker as LeafletMarker & { on?: (event: string, handler: (event: { latlng: MapPosition }) => void) => LeafletMarker };
    markerWithEvents.on?.('dragend', ({ latlng }) => {
      this.position = latlng;
      this.emitPosition(latlng);
    });
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['position'] && this.map && this.marker) {
      this.marker.setLatLng([this.position.lat, this.position.lng]);
      this.map.setView([this.position.lat, this.position.lng], Math.max(12, 14));
    }
  }

  setPosition(position: MapPosition): void {
    this.position = position;
    this.marker?.setLatLng([position.lat, position.lng]);
    this.map?.setView([position.lat, position.lng], Math.max(14, 12));
    this.emitPosition(position);
  }

  confirmSelection(): void {
    this.positionConfirmed.emit({
      lat: Number(this.position.lat.toFixed(6)),
      lng: Number(this.position.lng.toFixed(6)),
    });
  }

  ngOnDestroy(): void {
    this.map?.remove();
  }

  private emitPosition(position: MapPosition): void {
    const rounded = { lat: Number(position.lat.toFixed(6)), lng: Number(position.lng.toFixed(6)) };
    this.lastEmitted = rounded;
    this.positionChange.emit(rounded);
  }
}
