import { MapPosition } from '../../shared/position-map/position-map.component';

/** Modèles du lot 1 (vergers), calqués sur OrchardDto, OrchardRequestDto, ParcelDto et VarietyDto. */

export type Irrigation = 'RAINFED' | 'IRRIGATED';

export interface Parcel {
  parcelCode: string;
  areaHa: number;
  treeCount: number;
  varietyId: string;
  plantationYear: number;
  irrigation: Irrigation;
}

export interface Orchard {
  id: string;
  code: string;
  farmerId: string;
  name: string;
  delegation: string;
  location: unknown;
  totalAreaHa: number;
  treeCount: number;
  parcels: Parcel[];
  maturityLevel: number | null;
  dataOrigin: string;
  createdAt: string;
  updatedAt: string;
}

/** Corps de POST/PUT /api/orchards. farmerId est ignoré pour un agriculteur (imposé par le jeton). */
export interface OrchardRequest {
  farmerId?: string;
  name: string;
  delegation: string;
  location: GeoPoint;
  parcels: Parcel[];
  maturityLevel: number | null;
}

export interface Variety {
  id: string;
  code: string;
  name: string;
  usage: string;
}

export interface FarmerOption {
  id: string;
  code: string;
  label: string;
}

export const IRRIGATION_LABELS: Record<Irrigation, string> = {
  RAINFED: 'Pluvial (non irrigué)',
  IRRIGATED: 'Irrigué',
};

// ---- Position : seul endroit à adapter si GeoPointDto change ----

/** Format de GeoPointDto côté backend. */
export interface GeoPoint {
  latitude: number;
  longitude: number;
}

export const DEFAULT_POSITION: MapPosition = { lat: 34.7406, lng: 10.7603 };

/** Lit une position renvoyée par l'API. */
export function readPoint(value: unknown): MapPosition | null {
  const p = value as { latitude?: number; longitude?: number; coordinates?: number[] } | null;
  if (!p) return null;
  if (typeof p.latitude === 'number' && typeof p.longitude === 'number') {
    return { lat: p.latitude, lng: p.longitude };
  }
  if (Array.isArray(p.coordinates) && p.coordinates.length >= 2) {
    return { lat: p.coordinates[1], lng: p.coordinates[0] };
  }
  return null;
}

export function writePoint(pos: MapPosition): GeoPoint {
  return { latitude: pos.lat, longitude: pos.lng };
}