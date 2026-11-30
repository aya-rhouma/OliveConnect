import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';
import { MapPosition, PositionMapComponent } from '../../shared/position-map/position-map.component';
import { DEFAULT_POSITION, Orchard, readPoint, writePoint } from '../orchards/orchard.models';
import { OrchardService } from '../orchards/orchard.service';
import {
  Alert, ALERT_SEVERITY_LABELS, ALERT_STATUS_LABELS, ALERT_TYPE_LABELS, AlertSeverity, AlertStatus, AlertType,
  NEXT_STATUSES,
} from './alert.models';
import { AlertService } from './alert.service';

const PAGE_SIZE = 20;

/**
 * Signalement et suivi des alertes (T51). Tous les rôles autorisés signalent une alerte avec une position ;
 * le personnel (administrateur, responsable de collecte, chef d'équipe) fait avancer son statut.
 * L'agriculteur ne voit que ses alertes (filtre serveur).
 */
@Component({
  selector: 'app-alerts-page',
  imports: [ReactiveFormsModule, DatePipe, DecimalPipe, PositionMapComponent],
  templateUrl: './alerts.page.html',
  styleUrl: './alerts.page.css',
})
export class AlertsPage implements OnInit {
  private readonly api = inject(AlertService);
  private readonly orchardApi = inject(OrchardService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly typeLabels = ALERT_TYPE_LABELS;
  protected readonly severityLabels = ALERT_SEVERITY_LABELS;
  protected readonly statusLabels = ALERT_STATUS_LABELS;
  protected readonly types = Object.keys(ALERT_TYPE_LABELS) as AlertType[];
  protected readonly severities = Object.keys(ALERT_SEVERITY_LABELS) as AlertSeverity[];
  protected readonly statuses = Object.keys(ALERT_STATUS_LABELS) as AlertStatus[];
  protected readonly nextStatuses = NEXT_STATUSES;
  protected readonly canManage = computed(() => this.auth.hasRole('ADMIN', 'COLLECTION_MANAGER', 'TEAM_LEADER'));

  protected readonly alerts = signal<Alert[]>([]);
  protected readonly orchards = signal<Orchard[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly statusFilter = signal<AlertStatus | ''>('');
  protected readonly page = signal(0);
  protected readonly hasNext = signal(false);
  protected readonly totalPages = signal<number | null>(null);
  protected readonly expanded = signal<string | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly position = signal<MapPosition>(DEFAULT_POSITION);
  protected readonly locating = signal(false);
  protected readonly draftStatus = signal<AlertStatus | ''>('');
  protected readonly draftComment = signal('');
  protected readonly updating = signal(false);

  protected readonly form = this.fb.group({
    orchardId: ['', Validators.required],
    type: ['PEST_DISEASE' as AlertType, Validators.required],
    severity: ['MEDIUM' as AlertSeverity, Validators.required],
    description: ['', Validators.required],
    lat: [DEFAULT_POSITION.lat, [Validators.required, Validators.min(-90), Validators.max(90)]],
    lng: [DEFAULT_POSITION.lng, [Validators.required, Validators.min(-180), Validators.max(180)]],
  });

  ngOnInit(): void {
    this.load();
    this.orchardApi.list().subscribe({
      next: list => this.orchards.set(list),
      error: () => { /* les codes de verger restent affichés si la liste ne charge pas */ },
    });
  }

  // ------------------------------------------------------------ liste

  protected load(page = this.page()): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.list(this.statusFilter(), page, PAGE_SIZE).subscribe({
      next: res => {
        this.alerts.set(res.content ?? []);
        this.page.set(page);
        this.totalPages.set(res.totalPages ?? null);
        this.hasNext.set(res.totalPages !== undefined ? page + 1 < res.totalPages : (res.content?.length ?? 0) === PAGE_SIZE);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected setFilter(value: string): void {
    this.statusFilter.set(value as AlertStatus | '');
    this.expanded.set(null);
    this.load(0);
  }

  protected toggle(a: Alert): void {
    if (this.expanded() === a.code) {
      this.expanded.set(null);
      return;
    }
    this.expanded.set(a.code);
    this.draftStatus.set(NEXT_STATUSES[a.status][0] ?? '');
    this.draftComment.set('');
  }

  protected orchardLabel(ref: string): string {
    const o = this.orchards().find(x => x.id === ref || x.code === ref);
    return o ? `${o.name} (${o.code})` : ref;
  }

  protected positionText(a: Alert): string {
    const p = readPoint(a.location);
    return p ? `${p.lat.toFixed(5)}, ${p.lng.toFixed(5)}` : '—';
  }

  // ------------------------------------------------------------ changement de statut

  protected applyStatus(a: Alert): void {
    const status = this.draftStatus();
    if (!status) return;
    this.updating.set(true);
    this.error.set(null);
    this.notice.set(null);
    const comment = this.draftComment().trim();
    this.api.updateStatus(a.code, { status, comment: comment || undefined }).subscribe({
      next: updated => {
        this.updating.set(false);
        this.alerts.update(list => list.map(x => (x.code === updated.code ? updated : x)));
        this.draftStatus.set(NEXT_STATUSES[updated.status][0] ?? '');
        this.draftComment.set('');
        this.notice.set(`Alerte ${updated.code} : ${ALERT_STATUS_LABELS[updated.status].toLowerCase()}.`);
      },
      error: e => {
        this.updating.set(false);
        this.error.set(apiErrorMessage(e));
      },
    });
  }

  // ------------------------------------------------------------ signalement

  protected startNew(): void {
    this.form.reset({
      orchardId: '', type: 'PEST_DISEASE', severity: 'MEDIUM', description: '',
      lat: DEFAULT_POSITION.lat, lng: DEFAULT_POSITION.lng,
    });
    this.position.set(DEFAULT_POSITION);
    this.formError.set(null);
    this.notice.set(null);
    this.formOpen.set(true);
  }

  protected cancelForm(): void {
    this.formOpen.set(false);
    this.formError.set(null);
  }

  /** Centre la carte sur le verger choisi : l'agriculteur n'a plus qu'à affiner l'emplacement. */
  protected onOrchardChosen(ref: string): void {
    const o = this.orchards().find(x => x.code === ref);
    const pos = o ? readPoint(o.location) : null;
    if (pos) this.moveTo(pos);
  }

  protected onMapMoved(pos: MapPosition): void {
    this.position.set(pos);
    this.form.patchValue({ lat: pos.lat, lng: pos.lng });
  }

  protected onCoordinatesTyped(): void {
    const { lat, lng } = this.form.controls;
    if (lat.valid && lng.valid) this.position.set({ lat: lat.value, lng: lng.value });
  }

  protected useMyLocation(): void {
    if (!navigator.geolocation) {
      this.formError.set("La géolocalisation n'est pas disponible sur cet appareil.");
      return;
    }
    this.locating.set(true);
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        this.locating.set(false);
        this.moveTo({ lat: Number(coords.latitude.toFixed(6)), lng: Number(coords.longitude.toFixed(6)) });
      },
      () => {
        this.locating.set(false);
        this.formError.set("Position inaccessible : vérifiez l'autorisation de localisation.");
      },
      { enableHighAccuracy: true, timeout: 10000 },
    );
  }

  protected save(): void {
    this.formError.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.formError.set('Formulaire incomplet : vérifiez les champs en rouge.');
      return;
    }
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.api.create({
      orchardId: v.orchardId, type: v.type, severity: v.severity,
      description: v.description.trim(), location: writePoint({ lat: v.lat, lng: v.lng }),
    }).subscribe({
      next: saved => {
        this.saving.set(false);
        this.formOpen.set(false);
        this.notice.set(`Alerte ${saved.code} signalée : le responsable de collecte est prévenu.`);
        this.load(0);
      },
      error: e => {
        this.saving.set(false);
        this.formError.set(apiErrorMessage(e));
      },
    });
  }

  private moveTo(pos: MapPosition): void {
    this.position.set(pos);
    this.form.patchValue({ lat: pos.lat, lng: pos.lng });
  }
}
