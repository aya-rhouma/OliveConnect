/** Modèles de l'écran « Référentiels et statistiques » (T54). */

export interface VarietyDetail {
  id: string;
  code: string;
  name: string;
  usage: 'OIL' | 'TABLE' | 'DUAL';
  /** Fourchette de teneur en huile (OilContentRangeDto) : affichée telle quelle, sans supposer ses champs. */
  oilContentPercent: unknown;
  /** Période de récolte (HarvestPeriodDto) : idem. */
  harvestPeriod: unknown;
  description: string | null;
}

export interface AgricultureStatistic {
  territory: string;
  territoryLevel: string | null;
  indicator: string;
  year: number;
  value: number;
  unit: string;
  source: string;
  sourceDataset: string;
  importedAt: string;
  dataOrigin: string;
}

export interface StatisticFilters {
  indicators: string[];
  territories: string[];
}

export type ImportStatus = 'RUNNING' | 'SUCCESS' | 'PARTIAL' | 'FAILED';

export interface ImportJob {
  id: string;
  source: string;
  startedAt: string;
  finishedAt: string | null;
  status: ImportStatus;
  readCount: number;
  insertedCount: number;
  updatedCount: number;
  rejectedCount: number;
  errors: string[] | null;
  triggeredBy: string | null;
}

export const USAGE_LABELS: Record<VarietyDetail['usage'], string> = { OIL: 'Huile', TABLE: 'Table', DUAL: 'Mixte' };

export const IMPORT_STATUS_LABELS: Record<ImportStatus, string> = {
  RUNNING: 'En cours', SUCCESS: 'Réussi', PARTIAL: 'Partiel', FAILED: 'Échec',
};

/** « 18 – 24 » à partir d'un objet {min, max} ou {startMonth, endMonth} : valeurs affichées dans l'ordre. */
export function describeRange(value: unknown): string {
  if (value === null || value === undefined) return '—';
  if (typeof value !== 'object') return String(value);
  const parts = Object.values(value as Record<string, unknown>).filter(v => v !== null && v !== '');
  return parts.length ? parts.join(' – ') : '—';
}
