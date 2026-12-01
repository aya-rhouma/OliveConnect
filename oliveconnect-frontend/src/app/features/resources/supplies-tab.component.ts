import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage, isVersionConflict } from '../../core/http/api-error';
import { LABELS, MovementType, Supply, SupplyItem, Tour } from '../../shared/models/lot2.models';
import { TourService } from '../tours/tour.service';
import { SupplyService } from './supply.service';

function iso(d: Date): string {
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

/** Action en cours sur une fourniture : approvisionnement, sortie ou changement de seuil. */
interface Action {
  code: string;
  kind: MovementType | 'THRESHOLD';
}

/**
 * Onglet « Approvisionnements » de l'écran T50 : stocks de filets et de vibreurs. Le stock ne
 * change que par des mouvements (entrée chez un fournisseur, sortie pour une tournée) ; le passage
 * sous le seuil prévient la logistique (notification envoyée par le backend).
 */
@Component({
  selector: 'app-supplies-tab',
  imports: [FormsModule, DatePipe],
  templateUrl: './supplies-tab.component.html',
  styleUrl: './resources-page.css',
})
export class SuppliesTab implements OnInit {
  private readonly api = inject(SupplyService);
  private readonly toursApi = inject(TourService);

  protected readonly labels = LABELS;
  protected readonly supplies = signal<Supply[]>([]);
  protected readonly tours = signal<Tour[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly action = signal<Action | null>(null);
  protected quantity = 1;
  protected supplier = '';
  protected tourCode = '';
  protected threshold = 0;
  protected readonly busy = signal(false);
  protected readonly actionError = signal<string | null>(null);

  protected readonly creating = signal(false);
  protected draft = { item: 'NET' as SupplyItem, label: '', unit: 'pièce', initialQuantity: 0, minimumStock: 0 };

  ngOnInit(): void {
    this.load();
    // tournées à venir ou en cours, pour rattacher une sortie de stock
    const today = new Date();
    const from = iso(new Date(today.getTime() - 7 * 86_400_000));
    const to = iso(new Date(today.getTime() + 30 * 86_400_000));
    this.toursApi.list(from, to).subscribe({
      next: list => this.tours.set(list.filter(t => t.status === 'PLANNED' || t.status === 'IN_PROGRESS')),
      error: () => this.tours.set([]),
    });
  }

  protected load(): void {
    this.loading.set(true);
    this.api.list().subscribe({
      next: list => {
        this.supplies.set(list);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected isLow(s: Supply): boolean {
    return s.quantityInStock < s.minimumStock;
  }

  /** Remplissage de la jauge : le seuil est placé au tiers, pour que « juste au-dessus » reste lisible. */
  protected gauge(s: Supply): number {
    const full = Math.max(s.minimumStock * 3, s.quantityInStock, 1);
    return Math.round((s.quantityInStock / full) * 100);
  }

  protected thresholdMark(s: Supply): number {
    const full = Math.max(s.minimumStock * 3, s.quantityInStock, 1);
    return Math.round((s.minimumStock / full) * 100);
  }

  /** 5 derniers mouvements, du plus récent au plus ancien. */
  protected recent(s: Supply) {
    return [...s.movements].reverse().slice(0, 5);
  }

  protected open(s: Supply, kind: Action['kind']): void {
    this.action.set({ code: s.code, kind });
    this.quantity = 1;
    this.supplier = '';
    this.tourCode = this.tours()[0]?.code ?? '';
    this.threshold = s.minimumStock;
    this.actionError.set(null);
  }

  protected isOpen(s: Supply, kind: Action['kind']): boolean {
    const a = this.action();
    return a?.code === s.code && a.kind === kind;
  }

  protected submit(s: Supply): void {
    const a = this.action();
    if (!a || this.busy()) return;
    this.busy.set(true);
    this.actionError.set(null);
    const request = a.kind === 'THRESHOLD'
      ? this.api.update(s.code, { label: s.label, unit: s.unit, minimumStock: this.threshold, version: s.version })
      : this.api.addMovement(s.code, {
          type: a.kind,
          quantity: this.quantity,
          supplier: a.kind === 'IN' ? (this.supplier.trim() || null) : null,
          tourCode: a.kind === 'OUT' ? this.tourCode : null,
        });
    request.subscribe({
      next: updated => {
        this.supplies.update(list => list.map(x => (x.code === updated.code ? updated : x)));
        this.notice.set(a.kind === 'IN' ? `${updated.code} : +${this.quantity} ${updated.unit}, stock ${updated.quantityInStock}.`
          : a.kind === 'OUT' ? `${updated.code} : ${this.quantity} ${updated.unit} sorti(s) pour ${this.tourCode}.`
          : `${updated.code} : seuil fixé à ${updated.minimumStock}.`);
        this.action.set(null);
        this.busy.set(false);
      },
      error: e => {
        this.busy.set(false);
        if (isVersionConflict(e)) {
          this.action.set(null);
          this.error.set(`${s.code} a changé entre-temps : la liste est rechargée.`);
          this.load();
        } else {
          this.actionError.set(apiErrorMessage(e)); // ex. « Stock insuffisant pour SUP-002 : ... »
        }
      },
    });
  }

  protected create(): void {
    if (this.busy() || this.draft.label.trim().length < 2) {
      this.actionError.set('Indiquez un libellé (2 caractères au moins).');
      return;
    }
    this.busy.set(true);
    this.actionError.set(null);
    this.api.create({ ...this.draft, label: this.draft.label.trim(), unit: this.draft.unit.trim() || 'pièce' }).subscribe({
      next: created => {
        this.notice.set(`${created.code} créée avec un stock de ${created.quantityInStock}.`);
        this.creating.set(false);
        this.draft = { item: 'NET', label: '', unit: 'pièce', initialQuantity: 0, minimumStock: 0 };
        this.busy.set(false);
        this.load();
      },
      error: e => {
        this.actionError.set(apiErrorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
