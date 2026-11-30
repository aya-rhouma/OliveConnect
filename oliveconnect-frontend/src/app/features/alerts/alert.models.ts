import { GeoPoint } from '../orchards/orchard.models';

/** Modèles du lot 1 (alertes), calqués sur AlertDto, AlertCreateDto, AlertStatusUpdateDto et StatusChangeDto. */

export type AlertType = 'PEST_DISEASE' | 'DROUGHT' | 'FROST' | 'FIRE' | 'THEFT' | 'EQUIPMENT' | 'OTHER';
export type AlertSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type AlertStatus = 'OPEN' | 'ACKNOWLEDGED' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';

export interface StatusChange {
  status: AlertStatus;
  at: string;
  by: string | null;
  comment: string | null;
}

export interface Alert {
  id: string;
  code: string;
  farmerId: string;
  orchardId: string;
  type: AlertType;
  severity: AlertSeverity;
  status: AlertStatus;
  description: string;
  location: unknown;
  createdBy: string | null;
  handledBy: string | null;
  statusHistory: StatusChange[];
  dataOrigin: string;
  createdAt: string;
  updatedAt: string;
}

export interface AlertCreate {
  orchardId: string;
  type: AlertType;
  severity: AlertSeverity;
  description: string;
  location: GeoPoint;
}

export interface AlertStatusUpdate {
  status: AlertStatus;
  comment?: string;
}

/** Page du lot 1 (PageResponseDto) : seuls `content` et, s'ils existent, `totalPages`/`totalElements` sont lus. */
export interface PageResponse<T> {
  content: T[];
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}

export const ALERT_TYPE_LABELS: Record<AlertType, string> = {
  PEST_DISEASE: 'Ravageurs / maladies', DROUGHT: 'Sécheresse', FROST: 'Gel', FIRE: 'Incendie',
  THEFT: 'Vol', EQUIPMENT: 'Matériel', OTHER: 'Autre',
};

export const ALERT_SEVERITY_LABELS: Record<AlertSeverity, string> = {
  LOW: 'Faible', MEDIUM: 'Moyenne', HIGH: 'Élevée', CRITICAL: 'Critique',
};

export const ALERT_STATUS_LABELS: Record<AlertStatus, string> = {
  OPEN: 'Ouverte', ACKNOWLEDGED: 'Prise en compte', IN_PROGRESS: 'En traitement', RESOLVED: 'Résolue', CLOSED: 'Clôturée',
};

/** Transitions proposées (le backend reste l'autorité et refuse les autres). */
export const NEXT_STATUSES: Record<AlertStatus, AlertStatus[]> = {
  OPEN: ['ACKNOWLEDGED'],
  ACKNOWLEDGED: ['IN_PROGRESS'],
  IN_PROGRESS: ['RESOLVED'],
  RESOLVED: ['IN_PROGRESS', 'CLOSED'],
  CLOSED: [],
};
