import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';
import { MapPosition, PositionMapComponent } from '../../shared/position-map/position-map.component';
import {
  DEFAULT_POSITION, FarmerOption, Irrigation, IRRIGATION_LABELS, Orchard, OrchardRequest, Parcel,
  readPoint, Variety, writePoint,
} from './orchard.models';
import { OrchardService } from './orchard.service';

/**
 * Gestion des vergers (T47). Personnel : tous les vergers, création pour un agriculteur choisi.
 * Agriculteur : ses vergers seulement. Surface et nombre d'arbres sont calculés par le serveur.
 */
@Component({
  selector: 'app-orchards-page',
  imports: [ReactiveFormsModule, DecimalPipe, PositionMapComponent],
  templateUrl: './orchards.page.html',
  styleUrl: './orchards.page.css',
})
export class OrchardsPage implements OnInit {
  private readonly api = inject(OrchardService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly irrigationLabels = IRRIGATION_LABELS;
  protected readonly irrigationOptions: Irrigation[] = ['RAINFED', 'IRRIGATED'];
  protected readonly isFarmer = computed(() => this.auth.hasRole('FARMER'));
  protected readonly isReadOnly = computed(() => this.auth.hasRole('TEAM_LEADER'));

  protected readonly orchards = signal<Orchard[]>([]);
  protected readonly varieties = signal<Variety[]>([]);
  protected readonly farmers = signal<FarmerOption[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly search = signal('');
  protected readonly delegationFilter = signal('');
  protected readonly expanded = signal<string | null>(null);
  /** null = formulaire fermé, 'new' = création, sinon code du verger modifié. */
  protected readonly editing = signal<string | null>(null);
  protected readonly position = signal<MapPosition>(DEFAULT_POSITION);

  protected readonly delegations = computed(() =>
    [...new Set(this.orchards().map(o => o.delegation))].sort((a, b) => a.localeCompare(b, 'fr')));

  protected readonly visible = computed(() => {
    const q = this.search().trim().toLowerCase();
    const deleg = this.delegationFilter();
    return this.orchards()
      .filter(o => !deleg || o.delegation === deleg)
      .filter(o => !q || [o.code, o.name, o.delegation, this.farmerLabel(o.farmerId)].some(v => v.toLowerCase().includes(q)))
      .sort((a, b) => a.code.localeCompare(b.code));
  });

  protected readonly totals = computed(() => ({
    area: this.visible().reduce((s, o) => s + o.totalAreaHa, 0),
    trees: this.visible().reduce((s, o) => s + o.treeCount, 0),
  }));

  protected readonly form = this.fb.group({
    farmerId: [''],
    name: ['', Validators.required],
    delegation: ['', Validators.required],
    lat: [DEFAULT_POSITION.lat, [Validators.required, Validators.min(-90), Validators.max(90)]],
    lng: [DEFAULT_POSITION.lng, [Validators.required, Validators.min(-180), Validators.max(180)]],
    maturityLevel: [null as number | null, [Validators.min(0), Validators.max(7)]],
    parcels: this.fb.array([this.newParcel()]),
  });

  protected get parcels() {
    return this.form.controls.parcels;
  }

  ngOnInit(): void {
    this.load();
    this.api.varieties().subscribe({
      next: v => this.varieties.set(v),
      error: e => this.error.set(apiErrorMessage(e)),
    });
    if (!this.isFarmer() && !this.isReadOnly()) {
      this.api.farmers().subscribe({
        next: f => this.farmers.set(f),
        error: () => { /* le code de l'agriculteur reste affiché si la liste ne charge pas */ },
      });
    }
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.list().subscribe({
      next: list => {
        this.orchards.set(list);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  // ------------------------------------------------------------ affichage

  protected toggle(code: string): void {
    this.expanded.update(c => (c === code ? null : code));
  }

  protected farmerLabel(farmerId: string): string {
    return this.farmers().find(f => f.id === farmerId)?.label ?? '';
  }

  protected varietyName(ref: string): string {
    const v = this.varieties().find(x => x.id === ref || x.code === ref);
    return v ? v.name : ref;
  }

  // ------------------------------------------------------------ formulaire

  protected startNew(): void {
    this.form.reset({ farmerId: '', name: '', delegation: '', lat: DEFAULT_POSITION.lat, lng: DEFAULT_POSITION.lng, maturityLevel: null });
    this.parcels.clear();
    this.parcels.push(this.newParcel());
    this.form.controls.farmerId.enable();
    this.position.set(DEFAULT_POSITION);
    this.openForm('new');
  }

  protected startEdit(o: Orchard): void {
    const pos = readPoint(o.location) ?? DEFAULT_POSITION;
    this.form.reset({
      farmerId: o.farmerId, name: o.name, delegation: o.delegation,
      lat: pos.lat, lng: pos.lng, maturityLevel: o.maturityLevel,
    });
    this.parcels.clear();
    o.parcels.forEach(p => this.parcels.push(this.newParcel(p)));
    this.form.controls.farmerId.disable(); // le propriétaire d'un verger ne change pas
    this.position.set(pos);
    this.openForm(o.code);
  }

  protected cancelForm(): void {
    this.editing.set(null);
    this.formError.set(null);
  }

  protected addParcel(): void {
    this.parcels.push(this.newParcel(undefined, this.parcels.length + 1));
  }

  protected removeParcel(index: number): void {
    if (this.parcels.length > 1) this.parcels.removeAt(index);
  }

  protected parcelTotals(): { area: number; trees: number } {
    const rows = this.parcels.getRawValue();
    return {
      area: rows.reduce((s, p) => s + (Number(p.areaHa) || 0), 0),
      trees: rows.reduce((s, p) => s + (Number(p.treeCount) || 0), 0),
    };
  }

  /** Clic ou déplacement du marqueur sur la carte. */
  protected onMapMoved(pos: MapPosition): void {
    this.position.set(pos);
    this.form.patchValue({ lat: pos.lat, lng: pos.lng });
  }

  /** Saisie manuelle des coordonnées : la carte suit si elles sont valides. */
  protected onCoordinatesTyped(): void {
    const { lat, lng } = this.form.controls;
    if (lat.valid && lng.valid) this.position.set({ lat: lat.value, lng: lng.value });
  }

  protected save(): void {
    this.formError.set(null);
    const v = this.form.getRawValue();
    const codes = v.parcels.map(p => p.parcelCode.trim());
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.formError.set('Formulaire incomplet : vérifiez les champs en rouge.');
      return;
    }
    if (!this.isFarmer() && !v.farmerId) {
      this.formError.set("Choisissez l'agriculteur propriétaire du verger.");
      return;
    }
    if (new Set(codes).size !== codes.length) {
      this.formError.set('Les codes de parcelle doivent être uniques dans un verger.');
      return;
    }

    const body: OrchardRequest = {
      farmerId: this.isFarmer() ? undefined : v.farmerId,
      name: v.name.trim(),
      delegation: v.delegation.trim(),
      location: writePoint({ lat: v.lat, lng: v.lng }),
      parcels: v.parcels.map(p => ({ ...p, parcelCode: p.parcelCode.trim() })),
      maturityLevel: v.maturityLevel,
    };
    const target = this.editing();
    this.saving.set(true);
    const call = target === 'new' ? this.api.create(body) : this.api.update(target as string, body);
    call.subscribe({
      next: saved => {
        this.saving.set(false);
        this.editing.set(null);
        this.notice.set(target === 'new' ? `Verger ${saved.code} créé.` : `Verger ${saved.code} mis à jour.`);
        this.load();
      },
      error: e => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(e));
      },
    });
  }

  protected remove(o: Orchard): void {
    if (!confirm(`Supprimer le verger ${o.code} (${o.name}) ? Cette action est définitive.`)) return;
    this.error.set(null);
    this.api.remove(o.code).subscribe({
      next: () => {
        this.notice.set(`Verger ${o.code} supprimé.`);
        this.load();
      },
      error: e => this.error.set(apiErrorMessage(e)),
    });
  }

  private openForm(target: string): void {
    this.notice.set(null);
    this.formError.set(null);
    this.editing.set(target);
  }

  private newParcel(p?: Parcel, rank = 1) {
    const year = new Date().getFullYear();
    const known = p ? this.varieties().find(v => v.id === p.varietyId || v.code === p.varietyId) : undefined;
    return this.fb.group({
      parcelCode: [p?.parcelCode ?? `P${rank}`, Validators.required],
      areaHa: [p?.areaHa ?? 1, [Validators.required, Validators.min(0.01)]],
      treeCount: [p?.treeCount ?? 0, [Validators.required, Validators.min(0)]],
      varietyId: [known?.id ?? p?.varietyId ?? '', Validators.required],
      plantationYear: [p?.plantationYear ?? year - 5, [Validators.required, Validators.min(1900), Validators.max(year)]],
      irrigation: [p?.irrigation ?? ('RAINFED' as Irrigation), Validators.required],
    });
  }
}
