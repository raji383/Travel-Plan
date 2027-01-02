import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { TransportType } from '../../models/transportation';
import { CreateTravelRequest, travelSearchParams, TravelStatus, TravelSummaryDto, TravelSuggestionDto } from '../../models/travel';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { TravelService } from '../../../core/services/travel-service';
import { ManagerPayoutService } from '../../../core/services/manager-payout.service';
import { catchError, debounceTime, distinctUntilChanged, of, switchMap, tap } from 'rxjs';
import { Router } from '@angular/router';
import { ConfirmDialog } from '../confirm-dialog/confirm-dialog';
type LayoutMode = 'grid' | 'list';

interface StatusOption {
  value: TravelStatus | null;
  label: string;
  icon: string;
}

interface TransportOption {
  value: TransportType | null;
  label: string;
  icon: string;
}

/** Soft, travel-flavoured gradients used when a travel has no cover image. */
const COVER_GRADIENTS: ReadonlyArray<readonly [string, string]> = [
  ['#6025eb', '#7c3aed'], // dusk
  ['#a95ef5', '#6025eb'], // open sea
  ['#14b8a6', '#6025eb'], // lagoon
  ['#f59e0b', '#ef4444'], // sunset
  ['#8e63f1', '#ec4899'], // twilight
  ['#10b981', '#a95ef5'], // tropics
];
@Component({
  imports: [ReactiveFormsModule, DatePipe, CurrencyPipe, ConfirmDialog],

  selector: 'app-travels',
  styleUrl: './travels.css',
  templateUrl: './travels.html',
  changeDetection: ChangeDetectionStrategy.OnPush,

})
export class Travels {

   private readonly travelService = inject(TravelService);
  private readonly managerPayoutService = inject(ManagerPayoutService);
   private readonly router = inject(Router);

  /** ISO currency code used to format prices (summary DTO has no currency). */
  readonly currency = input('MAD');
  /** Public browse mode shows published trips and omits administration actions. */
  readonly browseOnly = input(false);

  /** Events for the parent (dialogs, routing, confirmations…). */
  readonly createTravel = output<void>();
  readonly openTravel = output<TravelSummaryDto>();
  readonly editTravel = output<TravelSummaryDto>();
  readonly deleteTravel = output<TravelSummaryDto>();

  /** Soonest trip that has not started yet, among the loaded results. */
  protected readonly nextTravel = computed(() => {
    const today = new Date().setHours(0, 0, 0, 0);
    return this.travels()
      .filter((t) => this.toDate(t.startDate).getTime() >= today)
      .sort((a, b) => this.toDate(a.startDate).getTime() - this.toDate(b.startDate).getTime())[0];
  });

  /* ------------------------------ icons ------------------------------ */

  /* ---------------------------- filter data -------------------------- */
  protected readonly statusOptions: StatusOption[] = [
    { value: null, label: 'All', icon: 'compass' },
    { value: TravelStatus.PUBLISHED, label: 'Published', icon: 'rocket' },
    { value: TravelStatus.DRAFT, label: 'Draft', icon: 'circle-dashed' },
    { value: TravelStatus.ARCHIVED, label: 'Archived', icon: 'archive' },
    { value: TravelStatus.CANCELLED, label: 'Cancelled', icon: 'ban' },
  ];

  protected readonly transportOptions: TransportOption[] = [
    { value: null, label: 'Any transport', icon: 'compass' },
    { value: TransportType.FLIGHT, label: 'Flight', icon: 'plane' },
    { value: TransportType.TRAIN, label: 'Train', icon: 'train' },
    { value: TransportType.BUS, label: 'Bus', icon: 'bus' },
    { value: TransportType.BOAT, label: 'Boat', icon: 'ship' },
    { value: TransportType.CAR, label: 'Car', icon: 'car' },
    { value: TransportType.OTHER, label: 'Other', icon: 'navigation' },
  ];

  protected readonly pageSizes = [6, 9, 12, 24];
  protected readonly skeletons = Array.from({ length: 6 }, (_, i) => i);

  /* ------------------------------ state ------------------------------ */
  protected readonly searchControl = new FormControl('', { nonNullable: true });
  protected readonly createOpen = signal(false);
  protected readonly payoutEmailOpen = signal(false);
  protected readonly payoutEmailSaving = signal(false);
  protected readonly payoutEmailError = signal('');
  protected readonly saving = signal(false);
  protected readonly createError = signal('');
  protected readonly travelPendingDelete = signal<TravelSummaryDto | null>(null);
  protected readonly deleting = signal(false);
  protected readonly createForm = new FormGroup({
    title: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    description: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    startDate: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    endDate: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    basePrice: new FormControl<number>(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
    discountPercent: new FormControl<number>(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0), Validators.max(100)],
    }),
  });
  protected readonly payoutEmailForm = new FormGroup({
    paypalEmail: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(127)],
    }),
  });

  protected readonly layout = signal<LayoutMode>('grid');
  protected readonly q = signal('');
  protected readonly status = signal<TravelStatus | null>(null);
  protected readonly transport = signal<TransportType | null>(null);
  protected readonly startDate = signal('');
  protected readonly endDate = signal('');
  protected readonly minPrice = signal<number | null>(null);
  protected readonly maxPrice = signal<number | null>(null);
  protected readonly priceError = signal('');
  protected readonly sort = signal<'date' | 'price-asc' | 'price-desc'>('date');
  protected readonly page = signal(0); // 0-based (Spring Data)
  protected readonly size = signal(9);
  private readonly refreshTick = signal(0);

  protected readonly travels = signal<TravelSummaryDto[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly loading = signal(true);
  protected readonly error = signal(false);
  protected readonly suggestions = signal<TravelSuggestionDto[]>([]);
  protected readonly suggestionsLoading = signal(false);
  protected readonly suggestionsError = signal(false);
  protected readonly suggestionsOpen = signal(false);
  protected readonly activeSuggestion = signal(-1);

  /* ----------------------------- derived ----------------------------- */
  protected readonly hasFilters = computed(
    () =>
      !!this.q() ||
      this.status() !== null ||
      this.transport() !== null ||
      !!this.startDate() ||
      !!this.endDate() ||
      this.minPrice() !== null || this.maxPrice() !== null || this.sort() !== 'date',
  );

  private readonly request = computed<travelSearchParams & { _r: number }>(() => ({
    q: this.q() || undefined,
    status: this.browseOnly() ? TravelStatus.PUBLISHED : this.status() ?? undefined,
    transportType: this.transport() ?? undefined,
    startDate: this.startDate() || undefined,
    endDate: this.endDate() || undefined,
    minPrice: this.minPrice() ?? undefined,
    maxPrice: this.maxPrice() ?? undefined,
    sort: this.sort(),
    page: this.page(),
    size: this.size(),
    _r: this.refreshTick(),
  }));

  protected readonly rangeLabel = computed(() => {
    const total = this.totalElements();
    if (!total) return '0 results';
    const from = this.page() * this.size() + 1;
    const to = Math.min((this.page() + 1) * this.size(), total);
    return `Showing ${from}–${to} of ${total}`;
  });

  /** [1, '…', 4, 5, 6, '…', 12] style page list (values are 0-based indexes). */
  protected readonly pageItems = computed<Array<number | '…'>>(() => {
    const total = this.totalPages();
    const current = this.page();
    if (total <= 7) return Array.from({ length: total }, (_, i) => i);

    const items: Array<number | '…'> = [0];
    const start = Math.max(1, current - 1);
    const end = Math.min(total - 2, current + 1);
    if (start > 1) items.push('…');
    for (let i = start; i <= end; i++) items.push(i);
    if (end < total - 2) items.push('…');
    items.push(total - 1);
    return items;
  });

  constructor() {
    this.searchControl.valueChanges
      .pipe(
        debounceTime(250),
        distinctUntilChanged(),
        switchMap((value) => {
          const query = value.trim();
          this.suggestions.set([]);
          this.activeSuggestion.set(-1);
          this.suggestionsError.set(false);
          if (query.length < 2) {
            this.suggestionsLoading.set(false);
            this.suggestionsOpen.set(false);
            return of([] as TravelSuggestionDto[]);
          }
          this.suggestionsOpen.set(true);
          this.suggestionsLoading.set(true);
          return this.travelService.suggestions(query).pipe(
            catchError(() => {
              this.suggestionsError.set(true);
              return of([] as TravelSuggestionDto[]);
            }),
          );
        }),
        takeUntilDestroyed(),
      )
      .subscribe((items) => {
        this.suggestions.set(items.slice(0, 10));
        this.suggestionsLoading.set(false);
      });

    // Every change in filters / page / refresh → one request (latest wins)
    toObservable(this.request)
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.error.set(false);
        }),
        switchMap(({ _r, ...params }) =>
          this.travelService.search(params).pipe(
            catchError(() => {
              this.error.set(true);
              return of(null);
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((res) => {
        this.loading.set(false);
        if (res) {
          this.travels.set(res.content);
          this.totalElements.set(res.totalElements);
          this.totalPages.set(res.totalPages);
        } else {
          this.travels.set([]);
          this.totalElements.set(0);
          this.totalPages.set(0);
        }
      });
  }

  /* ----------------------------- actions ----------------------------- */
  protected handleSearchKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape') {
      this.suggestionsOpen.set(false);
      this.activeSuggestion.set(-1);
    } else if (this.suggestionsOpen() && this.suggestions().length && event.key === 'ArrowDown') {
      event.preventDefault();
      this.activeSuggestion.update((index) => (index + 1) % this.suggestions().length);
    } else if (this.suggestionsOpen() && this.suggestions().length && event.key === 'ArrowUp') {
      event.preventDefault();
      this.activeSuggestion.update((index) => index <= 0 ? this.suggestions().length - 1 : index - 1);
    } else if (event.key === 'Enter') {
      event.preventDefault();
      const selected = this.suggestions()[this.activeSuggestion()];
      if (selected) this.selectSuggestion(selected);
      else this.submitSearch();
    }
  }

  protected submitSearch(): void {
    const query = this.searchControl.value.trim();
    this.q.set(query);
    this.page.set(0);
    this.suggestionsOpen.set(false);
    this.activeSuggestion.set(-1);
  }

  protected selectSuggestion(suggestion: TravelSuggestionDto): void {
    this.searchControl.setValue(suggestion.title, { emitEvent: false });
    this.q.set(suggestion.title);
    this.suggestionsOpen.set(false);
    this.activeSuggestion.set(-1);
    this.page.set(0);
    if (suggestion.type === 'TRAVEL') {
      void this.router.navigate(this.browseOnly() ? ['/travels', suggestion.id] : ['/dashboard/travels', suggestion.id]);
    }
  }
  protected openTravelDetails(travel: TravelSummaryDto): void {
    this.openTravel.emit(travel);
    void this.router.navigate(this.browseOnly() ? ['/travels', travel.id] : ['/dashboard/travels', travel.id]);
  }

  protected openCreatePopup(): void {
    this.createForm.reset({
      title: '',
      description: '',
      startDate: '',
      endDate: '',
      basePrice: 0,
      discountPercent: 0,
    });
    this.createError.set('');
    this.createOpen.set(true);
  }

  protected requestDelete(travel: TravelSummaryDto): void {
    if (this.deleting()) return;
    this.travelPendingDelete.set(travel);
  }

  protected cancelDelete(): void {
    if (this.deleting()) return;
    this.travelPendingDelete.set(null);
  }

  protected confirmDelete(): void {
    const travel = this.travelPendingDelete();
    if (!travel || this.deleting()) return;

    this.deleting.set(true);
    this.travelService.delete(travel.id).subscribe({
      next: () => {
        this.deleting.set(false);
        this.travelPendingDelete.set(null);
        this.deleteTravel.emit(travel);
        if (this.travels().length === 1 && this.page() > 0) {
          this.page.update((currentPage) => currentPage - 1);
        } else {
          this.refresh();
        }
      },
      error: () => this.deleting.set(false),
    });
  }

  protected closeCreatePopup(): void {
    if (this.saving()) return;
    this.createOpen.set(false);
    this.createError.set('');
  }

  protected submitCreate(): void {
    this.createForm.markAllAsTouched();
    this.createError.set('');

    if (this.createForm.invalid) {
      this.createError.set('Please complete all required fields with valid values.');
      return;
    }

    const value = this.createForm.getRawValue();
    if (value.endDate < value.startDate) {
      this.createError.set('End date must be on or after the start date.');
      return;
    }

    const request: CreateTravelRequest = {
      title: value.title.trim(),
      description: value.description.trim(),
      startDate: value.startDate,
      endDate: value.endDate,
      basePrice: value.basePrice,
      discountPercent: value.discountPercent,
    };

    this.saving.set(true);
    this.travelService.create(request).subscribe({
      next: () => {
        this.saving.set(false);
        this.createOpen.set(false);
        this.createTravel.emit();
        this.refresh();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        if (error instanceof HttpErrorResponse && error.status === 428) {
          this.createOpen.set(false);
          this.payoutEmailError.set('');
          this.payoutEmailForm.reset({ paypalEmail: '' });
          this.payoutEmailOpen.set(true);
          return;
        }
        this.createError.set('We couldn’t create the travel. Please try again.');
      },
    });
  }

  protected closePayoutEmailPopup(): void {
    if (this.payoutEmailSaving()) return;
    this.payoutEmailOpen.set(false);
    this.createOpen.set(true);
  }

  protected savePayoutEmail(): void {
    this.payoutEmailForm.markAllAsTouched();
    if (this.payoutEmailSaving() || this.payoutEmailForm.invalid) return;

    this.payoutEmailSaving.set(true);
    this.payoutEmailError.set('');
    const email = this.payoutEmailForm.controls.paypalEmail.value.trim();
    this.managerPayoutService.updatePaypalEmail(email).subscribe({
      next: () => {
        this.payoutEmailSaving.set(false);
        this.payoutEmailOpen.set(false);
        this.createOpen.set(true);
        this.submitCreate();
      },
      error: (error: { error?: { message?: string } }) => {
        this.payoutEmailSaving.set(false);
        this.payoutEmailError.set(error.error?.message ?? 'We could not save your payout email. Please try again.');
      },
    });
  }

  /** Call from the parent after create / edit / delete to reload the list. */
  refresh(): void {
    this.refreshTick.update((n) => n + 1);
  }

  protected setStatus(value: TravelStatus | null): void {
    this.status.set(value);
    this.page.set(0);
  }

  protected setTransport(value: TransportType | null): void {
    this.transport.set(value);
    this.page.set(0);
  }

  protected setStartDate(value: string): void {
    this.startDate.set(value);
    this.page.set(0);
  }

  protected setEndDate(value: string): void {
    this.endDate.set(value);
    this.page.set(0);
  }

  protected setSize(value: string): void {
    this.size.set(Number(value));
    this.page.set(0);
  }

  protected setPrice(which: 'min' | 'max', value: string): void {
    const parsed = value === '' ? null : Number(value);
    if (parsed !== null && (!Number.isFinite(parsed) || parsed < 0 || !/^\d+(?:\.\d{1,2})?$/.test(value))) {
      this.priceError.set('Enter a non-negative price with up to 2 decimal places.');
      return;
    }
    const nextMin = which === 'min' ? parsed : this.minPrice();
    const nextMax = which === 'max' ? parsed : this.maxPrice();
    if (nextMin !== null && nextMax !== null && nextMin > nextMax) {
      this.priceError.set('Minimum price must be less than or equal to maximum price.');
      return;
    }
    this.priceError.set('');
    if (which === 'min') this.minPrice.set(parsed);
    else this.maxPrice.set(parsed);
    this.page.set(0);
  }

  protected setSort(value: string): void {
    if (value === 'date' || value === 'price-asc' || value === 'price-desc') {
      this.sort.set(value);
      this.page.set(0);
    }
  }

  protected goTo(index: number): void {
    if (index < 0 || index >= this.totalPages() || index === this.page()) return;
    this.page.set(index);
  }

  protected clearFilters(): void {
    this.searchControl.setValue('', { emitEvent: false });
    this.q.set('');
    this.status.set(null);
    this.transport.set(null);
    this.startDate.set('');
    this.endDate.set('');
    this.minPrice.set(null);
    this.maxPrice.set(null);
    this.priceError.set('');
    this.sort.set('date');
    this.page.set(0);
  }

  /* ----------------------------- helpers ----------------------------- */
  protected finalPrice(t: TravelSummaryDto): number {
    return t.basePrice * (1 - (t.discountPercent || 0) / 100);
  }

  protected durationDays(t: TravelSummaryDto): number {
    const ms = this.toDate(t.endDate).getTime() - this.toDate(t.startDate).getTime();
    return Math.max(1, Math.round(ms / 86_400_000) + 1);
  }

  protected toDate(iso: string): Date {
    // Avoid the UTC shift you get with new Date('YYYY-MM-DD')
    return new Date(`${iso}T00:00:00`);
  }

  protected cover(t: TravelSummaryDto): string {
    let hash = 0;
    for (const ch of t.id) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
    const [a, b] = COVER_GRADIENTS[hash % COVER_GRADIENTS.length];
    return `linear-gradient(135deg, ${a}, ${b})`;
  }

  protected statusLabel(s: TravelStatus): string {
    return this.statusOptions.find((o) => o.value === s)?.label ?? s;
  }

  protected statusIcon(s: TravelStatus) {
    return this.statusOptions.find((o) => o.value === s)?.icon ?? 'compass';
  }

  protected statusClass(s: TravelStatus): string {
    return `status-${s.toLowerCase()}`;
  }
}
