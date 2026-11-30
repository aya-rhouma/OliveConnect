import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { apiErrorMessage, isVersionConflict } from '../../core/http/api-error';
import { HarvestRequest, HarvestRequestStatus, LABELS } from '../../shared/models/lot2.models';
import { HarvestRequestService, OrchardOption } from './harvest-request.service';

interface Tab {
  key: string;
  label: string;
  statuses: HarvestRequestStatus[];
}

const TABS: Tab[] = [
  { key: 'todo', label: 'À traiter', statuses: ['DECLARED', 'VALIDATED'] },
  { key: 'tour', label: 'En tournée', statuses: ['PLANNED', 'IN_PROGRESS'] },
  { key: 'done', label: 'Terminées', statuses: ['COMPLETED'] },
  { key: 'cancelled', label: 'Annulées', statuses: ['CANCELLED'] },
];

/**
 * Demandes du responsable de collecte (T48) : file triée par priorité puis date souhaitée
 * (ordre du backend), validation et annulation des demandes, sélection des demandes validées
 * pour préparer une tournée (écran T53).
 */
@Component({
  selector: 'app-requests-queue-page',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './requests-queue.page.html',
  styleUrl: './requests-queue.page.css',
})
export class RequestsQueuePage implements OnInit {
  private readonly api = inject(HarvestRequestService);
  private readonly router = inject(Router);

  protected readonly labels = LABELS;
  protected readonly tabs = TABS;
  protected readonly tab = signal<Tab>(TABS[0]);
  protected readonly requests = signal<HarvestRequest[]>([]);
  protected readonly orchards = signal<Map<string, OrchardOption>>(new Map());
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal<string | null>(null);
  protected readonly expanded = signal<string | null>(null);
  protected readonly selected = signal<ReadonlySet<string>>(new Set());
  protected readonly search = signal('');

  /** Filtre texte sur le code, le verger (code, nom, délégation) et l'agriculteur. */
  protected readonly visible = computed(() => {
    const q = this.search().trim().toLowerCase();
    if (!q) return this.requests();
    return this.requests().filter(r => {
      const o = this.orchards().get(r.orchardCode);
      return [r.code, r.orchardCode, r.farmerCode, o?.name, o?.delegation]
        .some(v => v?.toLowerCase().includes(q));
    });
  });

  protected readonly counts = computed(() => {
    const list = this.requests();
    return {
      declared: list.filter(r => r.status === 'DECLARED').length,
      validated: list.filter(r => r.status === 'VALIDATED').length,
      urgent: list.filter(r => r.type === 'URGENT' && (r.status === 'DECLARED' || r.status === 'VALIDATED')).length,
    };
  });

  ngOnInit(): void {
    this.api.myOrchards().subscribe({
      next: list => this.orchards.set(new Map(list.map(o => [o.code, o]))),
      error: () => { /* les codes suffisent si les vergers ne chargent pas */ },
    });
    this.load();
  }

  protected selectTab(tab: Tab): void {
    this.tab.set(tab);
    this.selected.set(new Set());
    this.expanded.set(null);
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.queue(this.tab().statuses).subscribe({
      next: list => {
        this.requests.set(list);
        // on ne garde sélectionnées que les demandes encore validées
        const still = new Set(list.filter(r => r.status === 'VALIDATED').map(r => r.code));
        this.selected.update(s => new Set([...s].filter(c => still.has(c))));
        this.loading.set(false);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected validate(r: HarvestRequest): void {
    this.change(r, 'VALIDATED', undefined, `Demande ${r.code} validée : l'agriculteur est prévenu.`);
  }

  protected cancel(r: HarvestRequest): void {
    const reason = prompt(`Motif de l'annulation de ${r.code} (transmis dans l'historique) :`, '');
    if (reason === null) return; // abandon
    this.change(r, 'CANCELLED', reason.trim() || undefined, `Demande ${r.code} annulée.`);
  }

  protected toggleSelected(code: string): void {
    this.selected.update(s => {
      const next = new Set(s);
      if (next.has(code)) next.delete(code);
      else next.add(code);
      return next;
    });
  }

  /** Ouvre la planification de tournée (T53) avec les demandes choisies, dans l'ordre de la file. */
  protected planTour(): void {
    const codes = this.requests().filter(r => this.selected().has(r.code)).map(r => r.code);
    void this.router.navigate(['/collectes/tournees'], { queryParams: { demandes: codes.join(',') } });
  }

  protected toggleDetail(code: string): void {
    this.expanded.update(c => (c === code ? null : code));
  }

  protected orchardLabel(code: string): string {
    const o = this.orchards().get(code);
    return o ? `${o.name} — ${o.delegation}` : code;
  }

  private change(r: HarvestRequest, target: 'VALIDATED' | 'CANCELLED', comment: string | undefined, done: string): void {
    this.busy.set(r.code);
    this.error.set(null);
    this.notice.set(null);
    this.api.changeStatus(r.code, { targetStatus: target, comment, version: r.version }).subscribe({
      next: () => {
        this.busy.set(null);
        this.notice.set(done);
        this.load();
      },
      error: e => {
        this.busy.set(null);
        this.error.set(isVersionConflict(e)
          ? `${r.code} a été modifiée entre-temps (par l'agriculteur ou un autre responsable) : la liste est rechargée.`
          : apiErrorMessage(e));
        this.load();
      },
    });
  }
}
