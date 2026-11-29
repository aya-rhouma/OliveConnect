import { Component, model, signal } from '@angular/core';

/** Période au format ISO local (aaaa-mm-jj), comme attendu par <input type="date"> et par les API. */
export interface DateRange {
  from: string;
  to: string;
}

export function toIsoDate(d: Date): string {
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${mm}-${dd}`;
}

export function lastDays(n: number): DateRange {
  const to = new Date();
  const from = new Date();
  from.setDate(to.getDate() - (n - 1));
  return { from: toIsoDate(from), to: toIsoDate(to) };
}

export function yearToDate(): DateRange {
  const now = new Date();
  return { from: `${now.getFullYear()}-01-01`, to: toIsoDate(now) };
}

interface Preset {
  label: string;
  range: () => DateRange;
}

/**
 * Filtre de dates (T46) : périodes prédéfinies + dates libres.
 * Usage : <app-date-range-filter [(value)]="range" />  (range est un signal<DateRange>)
 * La valeur n'est modifiée que si la période est valide.
 */
@Component({
  selector: 'app-date-range-filter',
  template: `
    <div class="range">
      <div class="presets" role="group" aria-label="Périodes prédéfinies">
        @for (p of presets; track p.label) {
          <button type="button" class="btn btn-secondary" [class.active]="isActive(p)" (click)="apply(p)">{{ p.label }}</button>
        }
      </div>
      <label class="field">Du
        <input type="date" [value]="value().from" [max]="value().to" (change)="onFrom($event)" />
      </label>
      <label class="field">Au
        <input type="date" [value]="value().to" [min]="value().from" (change)="onTo($event)" />
      </label>
    </div>
    @if (error(); as message) {
      <p class="error-text" role="alert">{{ message }}</p>
    }
  `,
  styles: `
    .range { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 12px; }
    .presets { display: flex; flex-wrap: wrap; gap: 6px; }
    .field { margin: 0; }
    .btn.active { background: var(--oc-olive); border-color: var(--oc-olive); color: #fff; }
  `,
})
export class DateRangeFilterComponent {
  readonly value = model<DateRange>(lastDays(30));
  protected readonly error = signal<string | null>(null);

  protected readonly presets: Preset[] = [
    { label: '7 jours', range: () => lastDays(7) },
    { label: '30 jours', range: () => lastDays(30) },
    { label: '90 jours', range: () => lastDays(90) },
    { label: 'Cette année', range: yearToDate },
  ];

  protected isActive(p: Preset): boolean {
    const r = p.range();
    const v = this.value();
    return r.from === v.from && r.to === v.to;
  }

  protected apply(p: Preset): void {
    this.error.set(null);
    this.value.set(p.range());
  }

  protected onFrom(e: Event): void {
    this.update({ from: (e.target as HTMLInputElement).value });
  }

  protected onTo(e: Event): void {
    this.update({ to: (e.target as HTMLInputElement).value });
  }

  private update(part: Partial<DateRange>): void {
    const next = { ...this.value(), ...part };
    if (!next.from || !next.to) {
      this.error.set('Renseignez les deux dates.');
    } else if (next.from > next.to) {
      this.error.set('La date de début doit précéder la date de fin.');
    } else {
      this.error.set(null);
      this.value.set(next);
    }
  }
}
