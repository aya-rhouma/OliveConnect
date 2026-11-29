/**
 * Modèles du lot 2 (collectes et ressources), calqués sur les DTO Java du backend
 * (isims.oliveconnect.dto). Les références sont des codes métier (REQ-001, TOUR-001, RES-001...).
 * Les dates sans heure sont des chaînes ISO "AAAA-MM-JJ", les instants des chaînes ISO complètes.
 */

// ------------------------------------------------------------------ communs

export type DataOrigin = 'USER_ENTRY' | 'SYNTHETIC' | 'NASA_POWER' | 'OPEN_DATA_TN' | 'INS' | 'INM' | 'FAOSTAT' | 'OSM';

/** Page renvoyée par les listes paginées (notifications, « mes demandes »). */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Erreur renvoyée par les API du lot 2 (format ProblemDetail) : `detail` est affichable tel quel. */
export interface ApiProblem {
  status: number;
  title?: string;
  detail?: string;
}

// ---------------------------------------------------------- demandes de récolte

export type HarvestRequestType = 'PLANNED' | 'URGENT';
export type Priority = 'HIGH' | 'MEDIUM' | 'LOW';
export type HarvestRequestStatus = 'DECLARED' | 'VALIDATED' | 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';

export interface StatusChange {
  status: HarvestRequestStatus;
  at: string;
  byUsername: string | null;
}

export interface HarvestRequest {
  code: string;
  orchardCode: string;
  farmerCode: string;
  type: HarvestRequestType;
  priority: Priority;
  desiredDate: string;
  estimatedQuantityKg: number;
  status: HarvestRequestStatus;
  comment: string | null;
  tourCode: string | null;
  declaredAt: string;
  updatedAt: string | null;
  statusHistory: StatusChange[];
  version: number;
  dataOrigin: DataOrigin;
}

export interface HarvestRequestCreate {
  orchardCode: string;
  type: HarvestRequestType;
  priority: Priority;
  desiredDate: string;
  estimatedQuantityKg: number;
  comment?: string;
}

/** Validation (responsable) ou annulation ; `version` est celle lue par l'écran. */
export interface StatusChangeRequest {
  targetStatus: 'VALIDATED' | 'CANCELLED';
  comment?: string;
  version: number;
}

// ---------------------------------------------------------------- ressources

export type ResourceType = 'WORKER' | 'TRACTOR' | 'TRAILER';
export type ResourceStatus = 'AVAILABLE' | 'MAINTENANCE' | 'UNAVAILABLE';

export interface Resource {
  code: string;
  type: ResourceType;
  name: string;
  status: ResourceStatus;
  capacityKg: number | null;
  phone: string | null;
  notes: string | null;
  updatedAt: string | null;
  version: number;
  dataOrigin: DataOrigin;
}

export interface ResourceCreate {
  type: ResourceType;
  name: string;
  status?: ResourceStatus;
  capacityKg?: number | null;
  phone?: string | null;
  notes?: string | null;
}

export interface ResourceUpdate {
  name: string;
  status: ResourceStatus;
  capacityKg?: number | null;
  phone?: string | null;
  notes?: string | null;
  version: number;
}

export interface Booking {
  date: string;
  tourCode: string;
  tourStatus: TourStatus;
  stopCount: number;
}

/** Une ligne du calendrier : la ressource et ses jours de tournée sur la période. */
export interface ResourceCalendarRow {
  code: string;
  name: string;
  type: ResourceType;
  status: ResourceStatus;
  bookings: Booking[];
}

// ---------------------------------------------------------- approvisionnements

export type SupplyItem = 'NET' | 'VIBRATOR';
export type MovementType = 'IN' | 'OUT';

export interface SupplyMovement {
  type: MovementType;
  quantity: number;
  at?: string | null;
  supplier?: string | null;
  tourCode?: string | null;
}

export interface Supply {
  code: string;
  item: SupplyItem;
  label: string;
  unit: string;
  quantityInStock: number;
  minimumStock: number;
  movements: SupplyMovement[];
  updatedAt: string | null;
  version: number;
  dataOrigin: DataOrigin;
  belowMinimum?: boolean;
}

export interface SupplyCreate {
  item: SupplyItem;
  label: string;
  unit: string;
  initialQuantity: number;
  minimumStock: number;
}

export interface SupplyUpdate {
  label: string;
  unit: string;
  minimumStock: number;
  version: number;
}

// -------------------------------------------------------------------- tournées

export type TourStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type StopStatus = 'PENDING' | 'DONE' | 'SKIPPED';

export interface Stop {
  order: number;
  requestCode: string;
  orchardCode: string;
  plannedAt: string | null;
  status: StopStatus;
  collectedQuantityKg: number | null;
}

export interface Tour {
  code: string;
  date: string;
  status: TourStatus;
  teamLeaderUsername: string | null;
  pressCode: string | null;
  resourceCodes: string[];
  stops: Stop[];
  startedAt: string | null;
  completedAt: string | null;
  version: number;
  dataOrigin: DataOrigin;
}

export interface TourCreate {
  date: string;
  requestCodes: string[];
  resourceCodes: string[];
  pressCode?: string | null;
  teamLeaderUsername?: string | null;
}

export interface StopUpdate {
  status: 'DONE' | 'SKIPPED';
  collectedQuantityKg?: number | null;
}

// ----------------------------------------------------------------------- pesées

export type Quality = 'A' | 'B' | 'C';
export interface Press { code: string; name: string; status: 'ACTIVE' | 'INACTIVE' | 'MAINTENANCE'; }
export interface Weighing {
  code: string; tourCode: string; orchardCode: string; farmerCode: string; pressCode: string;
  grossWeightKg: number; tareKg: number; netWeightKg: number; quality: Quality; receivedAt: string; dataOrigin: DataOrigin;
}
export interface WeighingCreate {
  tourCode: string; orchardCode: string; pressCode: string; grossWeightKg: number; tareKg: number; quality: Quality;
}
export interface WeighingOptions {
  orchards: { code: string; name: string }[];
  tours: { code: string; date: string; status: TourStatus; pressCode: string; orchardCodes: string[] }[];
  presses: { code: string; name: string }[];
}

// --------------------------------------------------------------- notifications

export type NotificationType =
  | 'REQUEST_DECLARED' | 'REQUEST_STATUS_CHANGED' | 'TOUR_ASSIGNED' | 'ALERT_CREATED' | 'SUPPLY_LOW';

export interface AppNotification {
  id: string;
  type: NotificationType;
  title: string;
  message: string;
  entityType: string | null;
  entityCode: string | null;
  read: boolean;
  createdAt: string;
  readAt: string | null;
}

// ------------------------------------------------------------------- libellés

/** Libellés français pour l'affichage (badges, listes déroulantes). */
export const LABELS = {
  requestStatus: {
    DECLARED: 'Déclarée', VALIDATED: 'Validée', PLANNED: 'Planifiée',
    IN_PROGRESS: 'En cours', COMPLETED: 'Terminée', CANCELLED: 'Annulée',
  } satisfies Record<HarvestRequestStatus, string>,
  priority: { HIGH: 'Haute', MEDIUM: 'Moyenne', LOW: 'Basse' } satisfies Record<Priority, string>,
  requestType: { PLANNED: 'Planifiée', URGENT: 'Urgente' } satisfies Record<HarvestRequestType, string>,
  resourceType: { WORKER: 'Ouvrier', TRACTOR: 'Tracteur', TRAILER: 'Benne' } satisfies Record<ResourceType, string>,
  resourceStatus: {
    AVAILABLE: 'Disponible', MAINTENANCE: 'En maintenance', UNAVAILABLE: 'Indisponible',
  } satisfies Record<ResourceStatus, string>,
  tourStatus: {
    PLANNED: 'Planifiée', IN_PROGRESS: 'En cours', COMPLETED: 'Terminée', CANCELLED: 'Annulée',
  } satisfies Record<TourStatus, string>,
  stopStatus: { PENDING: 'À faire', DONE: 'Fait', SKIPPED: 'Sauté' } satisfies Record<StopStatus, string>,
  supplyItem: { NET: 'Filets', VIBRATOR: 'Vibreurs' } satisfies Record<SupplyItem, string>,
} as const;
