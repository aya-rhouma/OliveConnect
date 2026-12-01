import { DecimalPipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { apiErrorMessage, isVersionConflict } from '../../core/http/api-error';
import { LABELS, Resource, ResourceStatus, ResourceType } from '../../shared/models/lot2.models';
import { ResourceService } from './resource.service';

/**
 * Onglet « Ressources » de l'écran T50 : ouvriers, tracteurs et bennes. Création, modification
 * (avec la version lue : un conflit est expliqué puis la liste rechargée) et suppression.
 */
@Component({
  selector: 'app-resources-tab',
  imports: [ReactiveFormsModule, FormsModule, DecimalPipe],
  templateUrl: './resources-tab.component.html',
  styleUrl: './resources-page.css',
})
export class ResourcesTab implements OnInit {
  private readonly api = inject(ResourceService);

  protected readonly labels = LABELS;
  protected readonly types: ResourceType[] = ['WORKER', 'TRACTOR', 'TRAILER'];
  protected readonly statuses: ResourceStatus[] = ['AVAILABLE', 'MAINTENANCE', 'UNAVAILABLE'];

  protected readonly resources = signal<Resource[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected typeFilter: ResourceType | '' = '';
  protected statusFilter: ResourceStatus | '' = '';

  /** null = formulaire fermé ; '' = création ; code = modification de cette ressource. */
  protected readonly editing = signal<string | null>(null);
  private editedVersion = 0;
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    type: ['WORKER' as ResourceType, Validators.required],
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]],
    status: ['AVAILABLE' as ResourceStatus, Validators.required],
    capacityKg: [null as number | null, Validators.min(1)],
    phone: ['', Validators.pattern(/^\+?[0-9 ]{8,15}$/)],
    notes: ['', Validators.maxLength(500)],
  });

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.list(this.typeFilter || undefined, this.statusFilter || undefined).subscribe({
      next: list => {
        this.resources.set(list);
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected openCreate(): void {
    this.form.reset({ type: 'WORKER', name: '', status: 'AVAILABLE', capacityKg: null, phone: '', notes: '' });
    this.form.controls.type.enable();
    this.formError.set(null);
    this.editing.set('');
  }

  protected openEdit(r: Resource): void {
    this.form.reset({ type: r.type, name: r.name, status: r.status, capacityKg: r.capacityKg,
      phone: r.phone ?? '', notes: r.notes ?? '' });
    this.form.controls.type.disable(); // une benne reste une benne
    this.editedVersion = r.version;
    this.formError.set(null);
    this.editing.set(r.code);
  }

  protected close(): void {
    this.editing.set(null);
  }

  protected isTrailer(): boolean {
    return this.form.controls.type.value === 'TRAILER';
  }

  protected save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    if (v.type === 'TRAILER' && !v.capacityKg) {
      this.formError.set('Indiquez la capacité de la benne (kg) : elle sert au taux de remplissage.');
      return;
    }
    this.saving.set(true);
    this.formError.set(null);
    const fields = {
      name: v.name.trim(), status: v.status, capacityKg: v.capacityKg || null,
      phone: v.phone.trim() || null, notes: v.notes.trim() || null,
    };
    const code = this.editing();
    const request = code
      ? this.api.update(code, { ...fields, version: this.editedVersion })
      : this.api.create({ type: v.type, ...fields });
    request.subscribe({
      next: saved => {
        this.notice.set(code ? `${saved.code} enregistrée.` : `${saved.code} créée.`);
        this.saving.set(false);
        this.editing.set(null);
        this.load();
      },
      error: e => {
        this.saving.set(false);
        if (isVersionConflict(e)) {
          this.editing.set(null);
          this.error.set(`${code} a été modifiée entre-temps (affectation à une tournée ?) : rechargez-la puis recommencez.`);
          this.load();
        } else {
          this.formError.set(apiErrorMessage(e));
        }
      },
    });
  }

  protected remove(r: Resource): void {
    if (!confirm(`Supprimer définitivement ${r.code} (${r.name}) ?`)) return;
    this.error.set(null);
    this.api.delete(r.code).subscribe({
      next: () => {
        this.notice.set(`${r.code} supprimée.`);
        this.load();
      },
      // 409 si la ressource a déjà servi : le message du backend propose de la passer en UNAVAILABLE
      error: e => this.error.set(apiErrorMessage(e)),
    });
  }
}
