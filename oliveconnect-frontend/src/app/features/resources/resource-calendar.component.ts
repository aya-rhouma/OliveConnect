import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { apiErrorMessage } from '../../core/http/api-error';
import { Booking, LABELS, ResourceCalendarRow, ResourceType } from '../../shared/models/lot2.models';
import { ResourceService } from './resource.service';

/** AAAA-MM-JJ d'une date locale. */
function iso(d: Date): string {
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

function addDays(isoDate: string, days: number): string {
  const d = new Date(`${isoDate}T12:00:00`);
  d.setDate(d.getDate() + days);
  return iso(d);
}

function monday(isoDate: string): string {
  const d = new Date(`${isoDate}T12:00:00`);
  return addDays(isoDate, -((d.getDay() + 6) % 7));
}

/**
 * Calendrier des ressources (T41), composant réutilisable : une ligne par ressource, une colonne
 * par jour, les tournées en pastilles (API T37 GET /api/resources/calendar). La dernière ligne
 * compte les bennes libres par jour. Exemple :
 * <pre>
 * &lt;app-resource-calendar [days]="14" type="TRAILER" (dayClick)="planifier($event)" /&gt;
 * </pre>
 */
@Component({
  selector: 'app-resource-calendar',
  imports: [DatePipe],
  templateUrl: './resource-calendar.component.html',
  styleUrl: './resource-calendar.component.css',
})
export class ResourceCalendar {
  private readonly api = inject(ResourceService);

  /** Premier jour affiché (AAAA-MM-JJ) ; par défaut le lundi de la semaine en cours. */
  readonly start = input<string>(monday(iso(new Date())));
  /** Nombre de jours affichés (7 ou 14 conseillé). */
  readonly days = input(7);
  /** Type de ressource affiché au départ ; vide = tous. */
  readonly type = input<ResourceType | ''>('');

  /** Clic sur un jour (ex. ouvrir la planification d'une tournée à cette date). */
  readonly dayClick = output<string>();
  /** Clic sur une tournée. */
  readonly tourClick = output<string>();

  protected readonly labels = LABELS;
  protected readonly today = iso(new Date());
  protected readonly types: ResourceType[] = ['WORKER', 'TRACTOR', 'TRAILER'];

  protected readonly from = signal('');
  protected readonly length = signal(7);
  protected readonly typeFilter = signal<ResourceType | ''>('');
  protected readonly rows = signal<ResourceCalendarRow[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly dates = computed(() =>
    Array.from({ length: this.length() }, (_, i) => addDays(this.from(), i)));

  /** Index « code ressource|date » -> tournées, pour un affichage en O(1) par cellule. */
  private readonly index = computed(() => {
    const map = new Map<string, Booking[]>();
    for (const row of this.rows()) {
      for (const b of row.bookings) {
        const key = `${row.code}|${b.date}`;
        map.set(key, [...(map.get(key) ?? []), b]);
      }
    }
    return map;
  });

  /** Bennes disponibles et sans tournée active, par jour (aide à la planification). */
  protected readonly freeTrailers = computed(() => {
    const trailers = this.rows().filter(r => r.type === 'TRAILER' && r.status === 'AVAILABLE');
    return this.dates().map(d => trailers.filter(r => !this.bookingsOf(r.code, d)
      .some(b => b.tourStatus === 'PLANNED' || b.tourStatus === 'IN_PROGRESS')).length);
  });

  constructor() {
    // les entrées fixent l'état de départ ; la navigation interne le modifie ensuite
    effect(() => {
      this.from.set(this.start());
      this.length.set(Math.min(Math.max(this.days(), 1), 31));
      this.typeFilter.set(this.type());
    });
    effect(() => this.load(this.from(), this.length(), this.typeFilter()));
  }

  protected bookingsOf(code: string, date: string): Booking[] {
    return this.index().get(`${code}|${date}`) ?? [];
  }

  protected shift(direction: -1 | 1): void {
    this.from.update(d => addDays(d, direction * this.length()));
  }

  protected goToday(): void {
    this.from.set(this.length() === 7 ? monday(this.today) : this.today);
  }

  protected setLength(value: number): void {
    this.length.set(value);
  }

  protected setType(value: string): void {
    this.typeFilter.set(value as ResourceType | '');
  }

  private load(from: string, length: number, type: ResourceType | ''): void {
    if (!from) return;
    this.loading.set(true);
    this.error.set(null);
    this.api.calendar(from, addDays(from, length - 1), type || undefined).subscribe({
      next: rows => {
        this.rows.set(rows);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
