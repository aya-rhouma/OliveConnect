import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { Press, Quality, Tour, Weighing, WeighingCreate, WeighingOptions } from '../../shared/models/lot2.models';
import { PressService } from '../resources/press.service';
import { TourService } from '../tours/tour.service';
import { QUALITY_LABELS, WeighingService } from './weighing.service';

@Component({
  selector: 'app-weighings-page',
  imports: [FormsModule, DatePipe, DecimalPipe, RouterLink],
  templateUrl: './weighings.page.html',
  styleUrl: './weighings.page.css',
})
export class WeighingsPage {
  protected readonly auth = inject(AuthService);
  private readonly tourService = inject(TourService);
  private readonly pressService = inject(PressService);
  private readonly weighingService = inject(WeighingService);
  readonly isFarmer = computed(() => this.auth.user()?.role === 'FARMER');
  readonly today = new Date();
  readonly tours = signal<Tour[]>([]);
  readonly presses = signal<Press[]>([]);
  readonly weighings = signal<Weighing[]>([]);
  readonly farmerOptions = signal<WeighingOptions | null>(null);
  readonly showFarmerForm = signal(false);
  readonly tourCode = signal('');
  readonly selectedTour = computed(() => this.tours().find(t => t.code === this.tourCode()));
  readonly selectedFarmerTour = computed(() => this.farmerOptions()?.tours.find(t => t.code === this.tourCode()));
  readonly farmerOrchardsForTour = computed(() => {
    const allowed = this.selectedFarmerTour()?.orchardCodes ?? [];
    return this.farmerOptions()?.orchards.filter(o => allowed.includes(o.code)) ?? [];
  });
  readonly assignedPressLabel = computed(() => {
    const code = this.selectedFarmerTour()?.pressCode;
    if (!code) return this.tourCode() ? 'Aucun pressoir associé à cette tournée' : 'Sélectionnez d’abord une tournée';
    const press = this.farmerOptions()?.presses.find(p => p.code === code);
    return press ? `${press.code} · ${press.name}` : code;
  });
  readonly loadError = signal('');
  readonly formError = signal('');
  readonly success = signal('');
  readonly saving = signal(false);
  readonly qualities: Quality[] = ['A', 'B', 'C'];
  readonly qualityLabels = QUALITY_LABELS;
  orchardCode = '';
  pressCode = '';
  grossWeightKg: number | null = null;
  tareKg = 0;
  quality: Quality = 'A';
  get netWeight(): number {
    return Math.max(0, Number(this.grossWeightKg || 0) - Number(this.tareKg || 0));
  }

  constructor() {
    if (this.isFarmer()) {
      this.weighingService.mine().subscribe({
        next: list => this.weighings.set(list),
        error: () => this.loadError.set('Impossible de charger vos pesées. Vérifiez votre connexion puis réessayez.'),
      });
      this.weighingService.options().subscribe({
        next: options => this.farmerOptions.set(options),
        error: () => this.loadError.set('Impossible de charger les tournées et vergers disponibles pour une pesée.'),
      });
      return;
    }
    const end = this.dateKey(new Date());
    const startDate = new Date(); startDate.setDate(startDate.getDate() - 30);
    this.tourService.list(this.dateKey(startDate), end).subscribe({
      next: list => this.tours.set(list.filter(t => t.status === 'IN_PROGRESS' || t.status === 'COMPLETED')),
      error: () => this.loadError.set('Impossible de charger les tournées. Vérifiez votre connexion puis réessayez.'),
    });
    this.pressService.list('ACTIVE').subscribe({
      next: list => this.presses.set(list),
      error: () => this.loadError.set('Impossible de charger les pressoirs actifs.'),
    });
  }

  selectTour(code: string): void {
    this.tourCode.set(code);
    this.orchardCode = '';
    this.pressCode = this.isFarmer() ? this.selectedFarmerTour()?.pressCode ?? '' : this.selectedTour()?.pressCode ?? '';
  }

  focusEntryForm(): void {
    if (this.isFarmer()) {
      this.showFarmerForm.set(true);
      window.setTimeout(() => document.getElementById('formulaire-pesee-agriculteur')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
    } else {
      document.getElementById('formulaire-pesee')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }

  submit(): void {
    this.formError.set(''); this.success.set('');
    const hasTour = this.isFarmer() ? Boolean(this.selectedFarmerTour()) : Boolean(this.selectedTour());
    if (!hasTour || !this.orchardCode || !this.pressCode || !this.grossWeightKg || this.grossWeightKg <= 0) {
      this.formError.set('Renseignez la tournée, le verger, le pressoir et un poids brut supérieur à zéro.'); return;
    }
    if (Number(this.tareKg || 0) > this.grossWeightKg) {
      this.formError.set('La tare ne peut pas dépasser le poids brut.'); return;
    }
    const payload: WeighingCreate = { tourCode: this.tourCode(), orchardCode: this.orchardCode, pressCode: this.pressCode,
      grossWeightKg: Number(this.grossWeightKg), tareKg: Number(this.tareKg || 0), quality: this.quality };
    this.saving.set(true);
    this.weighingService.create(payload).subscribe({
      next: weighing => {
        this.success.set(weighing.code); this.grossWeightKg = null; this.tareKg = 0; this.orchardCode = ''; this.saving.set(false);
        if (this.isFarmer()) {
          this.weighingService.mine().subscribe({ next: list => this.weighings.set(list) });
          this.showFarmerForm.set(false);
        }
      },
      error: err => { this.formError.set(err?.error?.detail || 'La pesée n’a pas pu être enregistrée.'); this.saving.set(false); },
    });
  }

  private dateKey(date: Date): string { return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`; }
}
