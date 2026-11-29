import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { PressCapacity, PressService } from '../resources/press.service';

type StatusFilter = 'ALL' | PressCapacity['status'];

@Component({
  selector: 'app-press-capacity-page',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './press-capacity.page.html',
  styleUrl: './press-capacity.page.css',
})
export class PressCapacityPage {
  private readonly pressService = inject(PressService);

  readonly presses = signal<PressCapacity[]>([]);
  readonly drafts = signal<Record<string, number>>({});
  readonly filter = signal<StatusFilter>('ALL');
  readonly loading = signal(true);
  readonly loadError = signal('');
  readonly saveError = signal('');
  readonly success = signal('');
  readonly savingCode = signal('');
  readonly filteredPresses = computed(() => {
    const filter = this.filter();
    return filter === 'ALL' ? this.presses() : this.presses().filter(press => press.status === filter);
  });
  readonly totalCapacity = computed(() => this.presses().reduce((sum, press) => sum + press.capacityKg, 0));
  readonly availableCapacity = computed(() => this.presses().reduce((sum, press) => sum + press.availableCapacityKg, 0));
  readonly activeCount = computed(() => this.presses().filter(press => press.status === 'ACTIVE').length);

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set('');
    this.pressService.listCapacity().subscribe({
      next: presses => {
        this.presses.set(presses);
        this.drafts.set(Object.fromEntries(presses.map(press => [press.code, press.availableCapacityKg])));
        this.loading.set(false);
      },
      error: () => {
        this.loadError.set('Impossible de charger les capacités des pressoirs. Vérifiez votre connexion puis réessayez.');
        this.loading.set(false);
      },
    });
  }

  setDraft(code: string, value: string): void {
    const parsed = value === '' ? Number.NaN : Number(value);
    this.drafts.update(drafts => ({ ...drafts, [code]: parsed }));
    this.saveError.set('');
    this.success.set('');
  }

  save(press: PressCapacity): void {
    const value = this.drafts()[press.code];
    this.saveError.set('');
    this.success.set('');
    if (!Number.isFinite(value) || value < 0 || value > press.capacityKg) {
      this.saveError.set(`La capacité disponible doit être comprise entre 0 et ${press.capacityKg.toLocaleString('fr-FR')} kg.`);
      return;
    }
    if (value === press.availableCapacityKg) return;

    this.savingCode.set(press.code);
    this.pressService.updateAvailableCapacity(press.code, value).subscribe({
      next: updated => {
        this.presses.update(presses => presses.map(item => item.code === updated.code ? updated : item));
        this.drafts.update(drafts => ({ ...drafts, [updated.code]: updated.availableCapacityKg }));
        this.success.set(`Capacité de ${updated.name} mise à jour.`);
        this.savingCode.set('');
      },
      error: (error: HttpErrorResponse) => {
        this.saveError.set(error.error?.detail ?? 'La mise à jour a échoué. Vérifiez votre connexion puis réessayez.');
        this.savingCode.set('');
      },
    });
  }

  utilization(press: PressCapacity): number {
    return press.capacityKg > 0 ? Math.min(100, Math.max(0, (press.availableCapacityKg / press.capacityKg) * 100)) : 0;
  }

  statusLabel(status: PressCapacity['status']): string {
    return { ACTIVE: 'En activité', INACTIVE: 'Inactif', MAINTENANCE: 'En maintenance' }[status];
  }
}
