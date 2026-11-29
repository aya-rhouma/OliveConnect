import { DecimalPipe } from '@angular/common';
import { Component, ViewChild, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MapPosition, PositionMapComponent } from '../../shared/position-map/position-map.component';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  imports: [PositionMapComponent, DecimalPipe, RouterLink],
  selector: 'app-position-map-page',
  styleUrl: './position-map.page.css',
  templateUrl: './position-map.page.html',
})
export class PositionMapPage {
  protected readonly auth = inject(AuthService);
  @ViewChild(PositionMapComponent) private map?: PositionMapComponent;
  latitude = 34.7406;
  longitude = 10.7603;
  locating = false;
  locationError = '';
  locationName = 'Sfax, Tunisie';
  showConfirmation = false;

  onPositionChange(position: MapPosition): void {
    this.latitude = position.lat;
    this.longitude = position.lng;
    this.locationName = 'Position sélectionnée';
    this.locationError = '';
  }

  onLatitudeInput(event: Event): void {
    this.latitude = Number((event.target as HTMLInputElement).value);
    this.syncCoordinates();
  }

  onLongitudeInput(event: Event): void {
    this.longitude = Number((event.target as HTMLInputElement).value);
    this.syncCoordinates();
  }

  centerOnSelected(): void {
    this.map?.setPosition({ lat: this.latitude, lng: this.longitude });
  }

  onPositionConfirmed(position: MapPosition): void {
    this.latitude = position.lat;
    this.longitude = position.lng;
    this.showConfirmation = true;
    window.setTimeout(() => (this.showConfirmation = false), 3500);
  }

  useMyLocation(): void {
    if (!navigator.geolocation) {
      this.locationError = 'La géolocalisation n’est pas disponible sur cet appareil.';
      return;
    }
    this.locating = true;
    this.locationError = '';
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        this.latitude = coords.latitude;
        this.longitude = coords.longitude;
        this.locationName = 'Ma position actuelle';
        this.locating = false;
        this.map?.setPosition({ lat: this.latitude, lng: this.longitude });
      },
      () => {
        this.locationError = 'Position inaccessible. Vérifiez l’autorisation de localisation.';
        this.locating = false;
      },
      { enableHighAccuracy: true, timeout: 10000 },
    );
  }

  confirmPosition(): void {
    this.map?.confirmSelection();
  }

  private syncCoordinates(): void {
    this.locationName = 'Coordonnées saisies';
    this.showConfirmation = false;
    if (this.latitude >= -90 && this.latitude <= 90 && this.longitude >= -180 && this.longitude <= 180) {
      this.map?.setPosition({ lat: this.latitude, lng: this.longitude });
    }
  }
}
