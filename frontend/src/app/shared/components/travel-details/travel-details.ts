import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { TransportationResponse, TransportType } from '../../models/transportation';
import { TravelDetailResponse, TravelStatus } from '../../models/travel';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { IconComponent, IconName } from './icons';
import { DestinationResponse } from '../../models/destination';
import { AccommodationResponse } from '../../models/accommodation';
import { ActivityResponse } from '../../models/activity';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, of, switchMap, tap } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { TravelService } from '../../../core/services/travel-service';
import { Router } from '@angular/router';

type LoadError = 'none' | 'notfound' | 'failed';

interface CostPart {
  key: string;
  label: string;
  hint: string;
  amount: number;
  pct: number;
}

const COVER_GRADIENTS: ReadonlyArray<readonly [string, string]> = [
  ['#2563eb', '#7c3aed'],
  ['#0ea5e9', '#2563eb'],
  ['#14b8a6', '#2563eb'],
  ['#f59e0b', '#ef4444'],
  ['#6366f1', '#ec4899'],
  ['#10b981', '#0ea5e9'],
];

const TRANSPORT_META: Record<TransportType, { label: string; icon: IconName }> = {
  [TransportType.FLIGHT]: { label: 'Flight', icon: 'plane' },
  [TransportType.TRAIN]: { label: 'Train', icon: 'train' },
  [TransportType.BUS]: { label: 'Bus', icon: 'bus' },
  [TransportType.BOAT]: { label: 'Boat', icon: 'boat' },
  [TransportType.CAR]: { label: 'Car', icon: 'car' },
  [TransportType.OTHER]: { label: 'Transfer', icon: 'compass' },
};

const STATUS_META: Record<TravelStatus, { label: string; icon: IconName }> = {
  [TravelStatus.DRAFT]: { label: 'Draft', icon: 'status-draft' },
  [TravelStatus.PUBLISHED]: { label: 'Published', icon: 'status-published' },
  [TravelStatus.ARCHIVED]: { label: 'Archived', icon: 'status-archived' },
  [TravelStatus.CANCELLED]: { label: 'Cancelled', icon: 'status-cancelled' },
};
@Component({
  imports: [DatePipe, CurrencyPipe, IconComponent],
  selector: 'app-travel-details',
  styleUrl: './travel-details.css',
  templateUrl: './travel-details.html',
  changeDetection: ChangeDetectionStrategy.OnPush,

  host: { '(document:keydown)': 'onKey($event)' },

})
export class TravelDetails {
  private readonly travelService = inject(TravelService);
  private readonly router = inject(Router);

  /** Travel id. With `withComponentInputBinding()` it binds straight from the route param `:travelId`. */
  readonly travelId = input.required<string>();
  readonly canEdit = input(false);
  readonly backUrl = input<string | null>(null);

  /** Hooks for the next step (edit / add dialogs). */
  readonly back = output<void>();
  readonly edit = output<TravelDetailResponse>();

  /* ------------------------------ state ------------------------------ */
  protected readonly travel = signal<TravelDetailResponse | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<LoadError>('none');
  private readonly refreshTick = signal(0);

  protected readonly collapsed = signal<ReadonlySet<string>>(new Set());
  protected readonly lightbox = signal<number | null>(null);
  protected readonly skeletons = [0, 1, 2];

  /* ----------------------------- derived ----------------------------- */
  protected readonly images = computed(() => this.travel()?.images ?? []);
  protected readonly mosaic = computed(() => this.images().slice(0, 5));
  protected readonly extraImages = computed(() => Math.max(0, this.images().length - 5));

  protected readonly destinations = computed<DestinationResponse[]>(() =>
    [...(this.travel()?.destinations ?? [])].sort((a, b) => a.position - b.position),
  );

  protected readonly transportations = computed<TransportationResponse[]>(() =>
    [...(this.travel()?.transportations ?? [])].sort((a, b) =>
      (a.departureTime ?? '9999').localeCompare(b.departureTime ?? '9999'),
    ),
  );

  protected readonly stayCount = computed(() =>
    this.destinations().reduce((n, d) => n + d.accommodations.length, 0),
  );
  protected readonly activityCount = computed(() =>
    this.destinations().reduce((n, d) => n + d.activities.length, 0),
  );

  protected readonly costParts = computed<CostPart[]>(() => {
    const dests = this.destinations();
    const sum = (xs: { price: number }[]) => xs.reduce((n, x) => n + (x.price || 0), 0);

    const transport = sum(this.transportations());
    const stays = sum(dests.flatMap((d) => d.accommodations));
    const acts = dests.flatMap((d) => d.activities);
    const included = sum(acts.filter((a) => !a.optional));
    const optional = sum(acts.filter((a) => a.optional));

    const total = transport + stays + included + optional;
    const part = (key: string, label: string, hint: string, amount: number): CostPart => ({
      key,
      label,
      hint,
      amount,
      pct: total > 0 ? (amount / total) * 100 : 0,
    });

    return [
      part('transport', 'Transport', 'Flights, trains and transfers', transport),
      part('stays', 'Stays', 'Hotels and accommodation', stays),
      part('activities', 'Activities', 'Included experiences', included),
      part('optional', 'Optional extras', 'Only if travellers add them', optional),
    ];
  });

  protected readonly costTotal = computed(() =>
    this.costParts().reduce((n, p) => n + p.amount, 0),
  );

  constructor() {
    toObservable(computed(() => ({ id: this.travelId(), tick: this.refreshTick() })))
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.error.set('none');
        }),
        switchMap(({ id }) =>
          this.travelService.getTravelById(id).pipe(
            catchError((err: HttpErrorResponse) => {
              this.error.set(err?.status === 404 ? 'notfound' : 'failed');
              return of(null);
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((res) => {
        this.loading.set(false);
        this.travel.set(res);
      });
  }

  /* ----------------------------- actions ----------------------------- */
  protected goBack(): void {
    this.back.emit();
    const backUrl = this.backUrl();
    if (backUrl) {
      void this.router.navigateByUrl(backUrl);
    }
  }

  /** Call from the parent after any update to reload the travel. */
  refresh(): void {
    this.refreshTick.update((n) => n + 1);
  }

  protected toggle(id: string): void {
    this.collapsed.update((set) => {
      const next = new Set(set);
      next.has(id) ? next.delete(id) : next.add(id);
      return next;
    });
  }

  protected isOpen(id: string): boolean {
    return !this.collapsed().has(id);
  }

  protected scrollToDestination(id: string): void {
    this.collapsed.update((set) => {
      const next = new Set(set);
      next.delete(id);
      return next;
    });
    setTimeout(() =>
      document.getElementById(`dest-${id}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' }),
    );
  }

  /* ----------------------------- lightbox ---------------------------- */
  protected openLightbox(index: number): void {
    this.lightbox.set(index);
  }

  protected closeLightbox(): void {
    this.lightbox.set(null);
  }

  protected stepLightbox(delta: number): void {
    const current = this.lightbox();
    const total = this.images().length;
    if (current === null || !total) return;
    this.lightbox.set((current + delta + total) % total);
  }

  protected onKey(event: KeyboardEvent): void {
    if (this.lightbox() === null) return;
    if (event.key === 'Escape') this.closeLightbox();
    if (event.key === 'ArrowRight') this.stepLightbox(1);
    if (event.key === 'ArrowLeft') this.stepLightbox(-1);
  }

  /* ----------------------------- helpers ----------------------------- */
  protected transportMeta(type: TransportType) {
    return TRANSPORT_META[type] ?? TRANSPORT_META[TransportType.OTHER];
  }

  protected statusMeta(status: TravelStatus) {
    return STATUS_META[status];
  }

  protected cover(id: string): string {
    let hash = 0;
    for (const ch of id) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
    const [a, b] = COVER_GRADIENTS[hash % COVER_GRADIENTS.length];
    return `linear-gradient(135deg, ${a}, ${b})`;
  }

  /** Whole nights between two LocalDate strings, or null if either is missing. */
  protected nights(from: string | null, to: string | null): number | null {
    if (!from || !to) return null;
    const ms = new Date(`${to}T00:00:00`).getTime() - new Date(`${from}T00:00:00`).getTime();
    const n = Math.round(ms / 86_400_000);
    return n >= 0 ? n : null;
  }

  /** "2h 35m" between two LocalDateTime strings. */
  protected travelTime(x: TransportationResponse): string | null {
    if (!x.departureTime || !x.arrivalTime) return null;
    const mins = Math.round(
      (new Date(x.arrivalTime).getTime() - new Date(x.departureTime).getTime()) / 60_000,
    );
    if (!Number.isFinite(mins) || mins <= 0) return null;
    const h = Math.floor(mins / 60);
    const m = mins % 60;
    return h ? (m ? `${h}h ${m}m` : `${h}h`) : `${m}m`;
  }

  protected sortedActivities(d: DestinationResponse): ActivityResponse[] {
    return [...d.activities].sort((a, b) =>
      (a.activityDate ?? '9999').localeCompare(b.activityDate ?? '9999'),
    );
  }

  protected sortedStays(d: DestinationResponse): AccommodationResponse[] {
    return [...d.accommodations].sort((a, b) =>
      (a.checkIn ?? '9999').localeCompare(b.checkIn ?? '9999'),
    );
  }

  protected plural(n: number, one: string, many = `${one}s`): string {
    return `${n} ${n === 1 ? one : many}`;
  }
}
