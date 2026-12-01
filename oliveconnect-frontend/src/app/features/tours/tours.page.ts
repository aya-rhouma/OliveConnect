import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { apiErrorMessage } from '../../core/http/api-error';
import { HarvestRequestService, OrchardOption } from '../harvest-requests/harvest-request.service';
import { ResourceService } from '../resources/resource.service';
import { HarvestRequest, LABELS, Resource, ResourceType, Tour } from '../../shared/models/lot2.models';
import { PressOption, TeamLeader, TourService } from './tour.service';

/** AAAA-MM-JJ d'une date locale. */
function iso(d: Date): string {
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
}

function addDays(isoDate: string, days: number): string {
  const d = new Date(`${isoDate}T12:00:00`);
  d.setDate(d.getDate() + days);
  return iso(d);
}

/** Lundi de la semaine d'une date. */
function monday(isoDate: string): string {
  const d = new Date(`${isoDate}T12:00:00`);
  return addDays(isoDate, -((d.getDay() + 6) % 7));
}

const TYPE_ORDER: ResourceType[] = ['WORKER', 'TRACTOR', 'TRAILER'];

/**
 * Tournées (T53), pour le responsable de collecte : planification d'une tournée (demandes
 * validées dans l'ordre de passage, ressources libres ce jour-là, pressoir, chef d'équipe) et
 * suivi des tournées de la semaine. Les demandes choisies sur l'écran T48 arrivent par ?demandes=.
 */
@Component({
  selector: 'app-tours-page',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './tours.page.html',
  styleUrl: './tours.page.css',
})
export class ToursPage implements OnInit {
  private readonly tours = inject(TourService);
  private readonly requestsApi = inject(HarvestRequestService);
  private readonly resourcesApi = inject(ResourceService);
  private readonly route = inject(ActivatedRoute);

  protected readonly labels = LABELS;
  protected readonly today = iso(new Date());
  protected readonly typeOrder = TYPE_ORDER;

  // ---- planification
  protected readonly date = signal(this.today);
  protected readonly validated = signal<HarvestRequest[]>([]);
  protected readonly chosen = signal<string[]>([]);
  protected readonly available = signal<Resource[]>([]);
  protected readonly chosenResources = signal<ReadonlySet<string>>(new Set());
  protected readonly presses = signal<PressOption[]>([]);
  protected readonly leaders = signal<TeamLeader[]>([]);
  protected readonly orchards = signal<Map<string, OrchardOption>>(new Map());
  protected pressCode = '';
  protected leaderEmail = '';
  protected readonly planning = signal(false);
  protected readonly planError = signal<string | null>(null);
  protected readonly planSuccess = signal<string | null>(null);

  protected readonly chosenRequests = computed(() => {
    const byCode = new Map(this.validated().map(r => [r.code, r]));
    return this.chosen().map(c => byCode.get(c)).filter((r): r is HarvestRequest => !!r);
  });
  protected readonly notChosen = computed(() => this.validated().filter(r => !this.chosen().includes(r.code)));
  protected readonly byType = computed(() => {
    const groups = new Map<ResourceType, Resource[]>(TYPE_ORDER.map(t => [t, []]));
    for (const r of this.available()) groups.get(r.type)?.push(r);
    return groups;
  });
  protected readonly totalKg = computed(() => this.chosenRequests().reduce((s, r) => s + r.estimatedQuantityKg, 0));
  protected readonly trailerKg = computed(() => this.available()
    .filter(r => r.type === 'TRAILER' && this.chosenResources().has(r.code))
    .reduce((s, r) => s + (r.capacityKg ?? 0), 0));
  /** Règles du backend affichées avant l'envoi : au moins un ouvrier et une benne. */
  protected readonly missing = computed(() => {
    const types = new Set(this.available().filter(r => this.chosenResources().has(r.code)).map(r => r.type));
    return (['WORKER', 'TRAILER'] as ResourceType[]).filter(t => !types.has(t)).map(t => LABELS.resourceType[t].toLowerCase());
  });

  // ---- semaine
  protected readonly weekStart = signal(monday(this.today));
  protected readonly weekTours = signal<Tour[]>([]);
  protected readonly loadingWeek = signal(true);
  protected readonly weekError = signal<string | null>(null);
  protected readonly expanded = signal<string | null>(null);
  protected readonly cancelling = signal<string | null>(null);

  ngOnInit(): void {
    const preselected = (this.route.snapshot.queryParamMap.get('demandes') ?? '').split(',').filter(Boolean);
    // chargements indépendants : une liste indisponible ne bloque pas les autres
    // jusqu'à 200 demandes validées, dans l'ordre de la file (priorité puis date)
    this.requestsApi.queue(['VALIDATED'], 0, 200).subscribe({
      next: ({ content: validated }) => {
        // les demandes choisies sur T48 au-delà des 200 premières sont chargées une par une
        const missing = preselected.filter(c => !validated.some(r => r.code === c));
        const extra = missing.length
          ? forkJoin(missing.map(c => this.requestsApi.get(c).pipe(catchError(() => of(null)))))
          : of([] as (HarvestRequest | null)[]);
        extra.subscribe(found => {
          const added = found.filter((r): r is HarvestRequest => r !== null && r.status === 'VALIDATED');
          const all = [...validated, ...added];
          this.validated.set(all);
          this.chosen.set(preselected.filter(c => all.some(r => r.code === c)));
        });
      },
      error: e => this.planError.set(apiErrorMessage(e)),
    });
    this.tours.presses().subscribe({ next: list => this.presses.set(list), error: () => this.presses.set([]) });
    this.tours.teamLeaders().subscribe({ next: list => this.leaders.set(list), error: () => this.leaders.set([]) });
    this.requestsApi.myOrchards().subscribe({ next: list => this.orchards.set(new Map(list.map(o => [o.code, o]))) });
    this.loadAvailable();
    this.loadWeek();
  }

  // ---- planification

  protected changeDate(value: string): void {
    this.date.set(value);
    this.loadAvailable();
  }

  protected add(code: string): void {
    this.chosen.update(list => [...list, code]);
  }

  protected remove(code: string): void {
    this.chosen.update(list => list.filter(c => c !== code));
  }

  /** Déplace un arrêt dans l'ordre de passage. */
  protected move(index: number, delta: -1 | 1): void {
    this.chosen.update(list => {
      const next = [...list];
      const target = index + delta;
      if (target < 0 || target >= next.length) return list;
      [next[index], next[target]] = [next[target], next[index]];
      return next;
    });
  }

  protected toggleResource(code: string): void {
    this.chosenResources.update(s => {
      const next = new Set(s);
      if (next.has(code)) next.delete(code);
      else next.add(code);
      return next;
    });
  }

  protected canPlan(): boolean {
    return this.chosen().length > 0 && this.missing().length === 0 && this.date() >= this.today && !this.planning();
  }

  protected plan(): void {
    if (!this.canPlan()) return;
    this.planning.set(true);
    this.planError.set(null);
    this.planSuccess.set(null);
    this.tours.create({
      date: this.date(),
      requestCodes: this.chosen(),
      resourceCodes: [...this.chosenResources()],
      pressCode: this.pressCode || null,
      teamLeaderUsername: this.leaderEmail || null,
    }).subscribe({
      next: tour => {
        this.planSuccess.set(`Tournée ${tour.code} planifiée le ${tour.date.split('-').reverse().join('/')} : `
          + `${tour.stops.length} arrêt(s). Les agriculteurs sont prévenus.`);
        this.validated.update(list => list.filter(r => !this.chosen().includes(r.code)));
        this.chosen.set([]);
        this.chosenResources.set(new Set());
        this.pressCode = '';
        this.leaderEmail = '';
        this.planning.set(false);
        this.loadAvailable();
        this.weekStart.set(monday(tour.date));
        this.loadWeek();
      },
      error: e => {
        this.planError.set(apiErrorMessage(e));
        this.planning.set(false);
        this.loadAvailable(); // une ressource a pu être réservée entre-temps
      },
    });
  }

  protected orchardLabel(code: string): string {
    const o = this.orchards().get(code);
    return o ? `${o.name} — ${o.delegation}` : code;
  }

  // ---- semaine

  protected shiftWeek(weeks: number): void {
    this.weekStart.update(d => addDays(d, 7 * weeks));
    this.loadWeek();
  }

  protected weekEnd(): string {
    return addDays(this.weekStart(), 6);
  }

  protected cancel(tour: Tour): void {
    if (!confirm(`Annuler la tournée ${tour.code} ? Ses ${tour.stops.length} demande(s) reviendront « à planifier ».`)) return;
    this.cancelling.set(tour.code);
    this.weekError.set(null);
    this.tours.cancel(tour.code).subscribe({
      next: () => {
        this.cancelling.set(null);
        this.loadWeek();
        this.requestsApi.queue(['VALIDATED'], 0, 200).subscribe(page => this.validated.set(page.content));
        this.loadAvailable();
      },
      error: e => {
        this.weekError.set(apiErrorMessage(e));
        this.cancelling.set(null);
      },
    });
  }

  protected toggleTour(code: string): void {
    this.expanded.update(c => (c === code ? null : code));
  }

  private loadAvailable(): void {
    this.resourcesApi.available(this.date()).subscribe({
      next: list => {
        this.available.set(list);
        const free = new Set(list.map(r => r.code));
        this.chosenResources.update(s => new Set([...s].filter(c => free.has(c))));
      },
      error: e => this.planError.set(apiErrorMessage(e)),
    });
  }

  private loadWeek(): void {
    this.loadingWeek.set(true);
    this.weekError.set(null);
    this.tours.list(this.weekStart(), this.weekEnd()).subscribe({
      next: list => {
        this.weekTours.set(list);
        this.loadingWeek.set(false);
      },
      error: e => {
        this.weekError.set(apiErrorMessage(e));
        this.loadingWeek.set(false);
      },
    });
  }
}
