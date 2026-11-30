import { DatePipe, DecimalPipe, LowerCasePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { apiErrorMessage, isVersionConflict } from '../../core/http/api-error';
import { NotificationService } from '../../core/services/notification.service';
import { HarvestRequest, HarvestRequestType, LABELS, Page, Priority } from '../../shared/models/lot2.models';
import { HarvestRequestService, OrchardOption } from './harvest-request.service';

const PAGE_SIZE = 10;

/** Date du jour au format AAAA-MM-JJ, dans le fuseau du navigateur. */
function today(): string {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

/**
 * Espace agriculteur (T44) : déclaration d'une récolte planifiée ou urgente pour l'un de ses
 * vergers, puis suivi de ses demandes (statut, tournée) avec annulation avant planification.
 */
@Component({
  selector: 'app-my-requests-page',
  imports: [ReactiveFormsModule, DatePipe, DecimalPipe, LowerCasePipe],
  templateUrl: './my-requests.page.html',
  styleUrl: './my-requests.page.css',
})
export class MyRequestsPage implements OnInit {
  private readonly api = inject(HarvestRequestService);
  private readonly notifications = inject(NotificationService);

  protected readonly labels = LABELS;
  protected readonly minDate = today();
  protected readonly orchards = signal<OrchardOption[]>([]);
  protected readonly page = signal<Page<HarvestRequest> | null>(null);
  protected readonly loadingList = signal(true);
  protected readonly listError = signal<string | null>(null);
  protected readonly submitting = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly success = signal<string | null>(null);
  protected readonly cancelling = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    orchardCode: ['', Validators.required],
    type: ['PLANNED' as HarvestRequestType, Validators.required],
    priority: ['MEDIUM' as Priority, Validators.required],
    desiredDate: [today(), Validators.required],
    estimatedQuantityKg: [0, [Validators.required, Validators.min(1)]],
    comment: ['', Validators.maxLength(500)],
  });

  ngOnInit(): void {
    this.api.myOrchards().subscribe({
      next: list => {
        this.orchards.set(list);
        if (list.length === 1) this.form.controls.orchardCode.setValue(list[0].code);
      },
      error: e => this.formError.set(apiErrorMessage(e)),
    });
    // une demande urgente est proposée en priorité haute (modifiable)
    this.form.controls.type.valueChanges.subscribe(type => {
      if (type === 'URGENT') this.form.controls.priority.setValue('HIGH');
    });
    this.loadPage(0);
  }

  protected submit(): void {
    this.success.set(null);
    if (this.form.invalid || this.submitting()) {
      this.form.markAllAsTouched();
      return;
    }
    if (this.form.controls.desiredDate.value < this.minDate) {
      this.formError.set('La date souhaitée ne peut pas être dans le passé.');
      return;
    }
    this.submitting.set(true);
    this.formError.set(null);
    const value = this.form.getRawValue();
    this.api.declare({ ...value, comment: value.comment.trim() || undefined }).subscribe({
      next: created => {
        this.success.set(`Demande ${created.code} envoyée au responsable de collecte.`);
        this.form.reset({ orchardCode: value.orchardCode, type: 'PLANNED', priority: 'MEDIUM', desiredDate: today(),
          estimatedQuantityKg: 0, comment: '' });
        this.submitting.set(false);
        this.loadPage(0);
      },
      error: e => {
        this.formError.set(apiErrorMessage(e));
        this.submitting.set(false);
      },
    });
  }

  /** L'agriculteur peut annuler tant que la demande n'est pas dans une tournée. */
  protected canCancel(r: HarvestRequest): boolean {
    return r.status === 'DECLARED' || r.status === 'VALIDATED';
  }

  protected cancel(r: HarvestRequest): void {
    if (!confirm(`Annuler la demande ${r.code} du ${r.desiredDate} ?`)) return;
    this.cancelling.set(r.code);
    this.listError.set(null);
    this.api.changeStatus(r.code, { targetStatus: 'CANCELLED', version: r.version }).subscribe({
      next: () => {
        this.cancelling.set(null);
        this.loadPage(this.page()?.page ?? 0);
      },
      error: e => {
        this.listError.set(isVersionConflict(e)
          ? `La demande ${r.code} vient d'être modifiée (validée ou planifiée ?) : la liste est rechargée.`
          : apiErrorMessage(e));
        this.cancelling.set(null);
        this.loadPage(this.page()?.page ?? 0);
      },
    });
  }

  protected loadPage(index: number): void {
    this.loadingList.set(true);
    this.api.mine(index, PAGE_SIZE).subscribe({
      next: page => {
        this.page.set(page);
        this.loadingList.set(false);
        this.notifications.refreshUnread().subscribe(); // un changement de statut a pu être notifié
      },
      error: e => {
        this.listError.set(apiErrorMessage(e));
        this.loadingList.set(false);
      },
    });
  }

  protected orchardLabel(code: string): string {
    const o = this.orchards().find(x => x.code === code);
    return o ? `${o.name} (${o.code})` : code;
  }
}
