import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { apiErrorMessage, isVersionConflict } from '../../core/http/api-error';
import { HarvestRequest, HarvestRequestStatus, LABELS, Page } from '../../shared/models/lot2.models';
import { HarvestRequestService, OrchardOption, QueueCounts } from './harvest-request.service';

const PAGE_SIZE = 50;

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
  protected readonly page = signal<Page<HarvestRequest> | null>(null);
  protected readonly requests = computed(() => this.page()?.content ?? []);
  /** Compteurs de toute la file, servis par l'API (la liste ne contient qu'une page). */
  protected readonly counts = signal<QueueCounts>({ declared: 0, validated: 0, urgent: 0 });
  protected readonly orchards = signal<Map<string, OrchardOption>>(new Map());
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal<string | null>(null);
  protected readonly expanded = signal<string | null>(null);
  /** Demandes choisies pour une tournée, dans l'ordre du choix ; conservées d'une page à l'autre. */
  protected readonly selected = signal<readonly string[]>([]);
  protected readonly search = signal('');

  /** Filtre texte sur la page affichée : code, verger (code, nom, délégation) et agriculteur. */
  protected readonly visible = computed(() => {
    const q = this.search().trim().toLowerCase();
    if (!q) return this.requests();
    return this.requests().filter(r => {
      const o = this.orchards().get(r.orchardCode);
      return [r.code, r.orchardCode, r.farmerCode, o?.name, o?.delegation]
        .some(v => v?.toLowerCase().includes(q));
    });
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
    this.selected.set([]);
    this.expanded.set(null);
    this.load(0);
  }

  /** Charge une page de la file (la page courante par défaut) et les compteurs. */
  protected load(index = this.page()?.page ?? 0): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.queueCounts().subscribe({ next: c => this.counts.set(c), error: () => { /* compteurs facultatifs */ } });
    this.api.queue(this.tab().statuses, index, PAGE_SIZE).subscribe({
      next: page => {
        // page vidée par une action (dernière demande validée ou annulée) : on revient à la précédente
        if (page.content.length === 0 && page.page > 0) return this.load(page.page - 1);
        this.page.set(page);
        // une demande de cette page qui n'est plus validée ne peut plus partir en tournée
        const notValidated = new Set(page.content.filter(r => r.status !== 'VALIDATED').map(r => r.code));
        this.selected.update(list => list.filter(c => !notValidated.has(c)));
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
    this.selected.update(list => (list.includes(code) ? list.filter(c => c !== code) : [...list, code]));
  }

  protected isSelected(code: string): boolean {
    return this.selected().includes(code);
  }

  /** Ouvre la planification de tournée (T53) avec les demandes choisies, dans l'ordre du choix. */
  protected planTour(): void {
    void this.router.navigate(['/collectes/tournees'], { queryParams: { demandes: this.selected().join(',') } });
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
