import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/http/api-error';
import { HarvestRequestService, OrchardOption } from '../harvest-requests/harvest-request.service';
import { HarvestRequest, LABELS, Stop, Tour } from '../../shared/models/lot2.models';
import { TourService } from './tour.service';

function iso(d: Date): string {
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

/** « 1 250 kg » : messages construits dans le code, hors des pipes localisés. */
function kg(value: number): string {
  return `${value.toLocaleString('fr-FR')} kg`;
}

/**
 * Vue simplifiée du chef d'équipe (T57), pensée pour le téléphone : ses tournées (ou celles sans
 * chef désigné), démarrage le jour venu, compte rendu de chaque arrêt (fait avec la quantité
 * ramassée, ou sauté) puis clôture. Le backend met à jour les demandes et prévient les agriculteurs.
 */
@Component({
  selector: 'app-team-leader-page',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './team-leader.page.html',
  styleUrl: './team-leader.page.css',
})
export class TeamLeaderPage implements OnInit {
  private readonly toursApi = inject(TourService);
  private readonly requestsApi = inject(HarvestRequestService);
  private readonly auth = inject(AuthService);

  protected readonly labels = LABELS;
  protected readonly today = iso(new Date());
  protected readonly tours = signal<Tour[]>([]);
  protected readonly orchards = signal<Map<string, OrchardOption>>(new Map());
  protected readonly requests = signal<Map<string, HarvestRequest>>(new Map());
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal<string | null>(null);
  /** Quantité saisie par arrêt, clé « TOUR-xxx|ordre ». */
  protected readonly quantities: Record<string, number | null> = {};

  /** Tournées à faire (planifiées ou en cours), de la plus proche à la plus lointaine. */
  protected readonly active = computed(() =>
    this.tours().filter(t => t.status === 'PLANNED' || t.status === 'IN_PROGRESS')
      .sort((a, b) => a.date.localeCompare(b.date)));
  /** Trois dernières tournées terminées, pour mémoire. */
  protected readonly done = computed(() =>
    this.tours().filter(t => t.status === 'COMPLETED')
      .sort((a, b) => b.date.localeCompare(a.date)).slice(0, 3));

  ngOnInit(): void {
    this.requestsApi.myOrchards().subscribe({
      next: list => this.orchards.set(new Map(list.map(o => [o.code, o]))),
      error: () => { /* les codes de verger suffisent */ },
    });
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    const from = iso(new Date(Date.now() - 14 * 86_400_000));
    const to = iso(new Date(Date.now() + 14 * 86_400_000));
    const me = this.auth.user()?.email;
    this.toursApi.list(from, to).subscribe({
      next: list => {
        // ses tournées, et celles sans chef désigné (le backend les lui autorise aussi) ; l'admin voit tout
        const mine = this.auth.hasRole('ADMIN') ? list : list.filter(t => !t.teamLeaderUsername || t.teamLeaderUsername === me);
        this.tours.set(mine);
        this.loading.set(false);
        this.loadRequests(mine);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.loading.set(false);
      },
    });
  }

  protected canStart(t: Tour): boolean {
    return t.status === 'PLANNED' && t.date <= this.today;
  }

  protected pending(t: Tour): number {
    return t.stops.filter(s => s.status === 'PENDING').length;
  }

  protected collected(t: Tour): number {
    return t.stops.reduce((sum, s) => sum + (s.collectedQuantityKg ?? 0), 0);
  }

  protected key(t: Tour, s: Stop): string {
    return `${t.code}|${s.order}`;
  }

  protected start(t: Tour): void {
    this.run(t.code, this.toursApi.start(t.code), `Tournée ${t.code} démarrée : bonne collecte !`);
  }

  protected report(t: Tour, s: Stop, status: 'DONE' | 'SKIPPED'): void {
    const quantity = this.quantities[this.key(t, s)];
    if (status === 'DONE' && (quantity === null || quantity === undefined || quantity < 0)) {
      this.error.set(`Indiquez la quantité ramassée pour l'arrêt ${s.order} (${s.requestCode}).`);
      return;
    }
    if (status === 'SKIPPED' && !confirm(`Sauter l'arrêt ${s.order} (${s.requestCode}) ? La demande sera replanifiée.`)) return;
    this.run(`${t.code}|${s.order}`,
      this.toursApi.recordStop(t.code, s.order, { status, collectedQuantityKg: status === 'DONE' ? quantity : null }),
      status === 'DONE' ? `Arrêt ${s.order} enregistré : ${kg(quantity ?? 0)}.` : `Arrêt ${s.order} sauté : l'agriculteur est prévenu.`);
  }

  protected complete(t: Tour): void {
    this.run(t.code, this.toursApi.complete(t.code), `Tournée ${t.code} terminée : ${kg(this.collected(t))} collectés.`);
  }

  protected orchardLabel(code: string): string {
    const o = this.orchards().get(code);
    return o ? `${o.name} — ${o.delegation}` : code;
  }

  protected estimate(requestCode: string): HarvestRequest | undefined {
    return this.requests().get(requestCode);
  }

  /** Lance une action, remplace la tournée par la version renvoyée par le serveur. */
  private run(busyKey: string, action: ReturnType<TourService['start']>, message: string): void {
    this.busy.set(busyKey);
    this.error.set(null);
    this.notice.set(null);
    action.subscribe({
      next: updated => {
        this.tours.update(list => list.map(t => (t.code === updated.code ? updated : t)));
        this.notice.set(message);
        this.busy.set(null);
      },
      error: e => {
        this.error.set(apiErrorMessage(e));
        this.busy.set(null);
        this.load(); // l'état a pu changer (autre chef, responsable)
      },
    });
  }

  /** Quantités estimées et commentaires des demandes des tournées à faire. */
  private loadRequests(tours: Tour[]): void {
    const codes = [...new Set(tours.filter(t => t.status !== 'COMPLETED' && t.status !== 'CANCELLED')
      .flatMap(t => t.stops.map(s => s.requestCode)))];
    if (codes.length === 0) return;
    forkJoin(codes.map(c => this.requestsApi.get(c).pipe(catchError(() => of(null))))).subscribe(list =>
      this.requests.set(new Map(list.filter((r): r is HarvestRequest => r !== null).map(r => [r.code, r]))));
  }
}
