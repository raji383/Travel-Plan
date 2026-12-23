import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { TransportationResponse, TransportType } from '../../models/transportation';
import { CreateTravelRequest, TravelDetailResponse, TravelStatus, UpdateTravelRequest } from '../../models/travel';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { IconComponent, IconName } from './icons';
import { CreateDestinationRequest, DestinationResponse } from '../../models/destination';
import { AccommodationResponse, CreateAccommodationRequest } from '../../models/accommodation';
import { ActivityResponse, CreateActivityRequest } from '../../models/activity';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, Observable, of, switchMap, tap } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { TravelService } from '../../../core/services/travel-service';
import { DestinationService } from '../../../core/services/destination-service';
import { TransportationService } from '../../../core/services/transportation-service';
import { AccommodationService } from '../../../core/services/accommodation-service';
import { ActivityService } from '../../../core/services/activity-service';
import { MediaService } from '../../../core/services/media-service';
import { FeedbackService } from '../../../core/services/feedback.service';
import { Router, RouterLink } from '@angular/router';
import { CreateTransportationRequest } from '../../models/transportation';
import { ConfirmDialog } from '../confirm-dialog/confirm-dialog';
import { AuthService } from '../../../core/services/auth.service';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { Feedback, CreateFeedbackRequest, FeedbackRating } from '../../models/feedback';
import { TravelSubscription } from '../../models/subscription';

type LoadError = 'none' | 'notfound' | 'failed';
type EditorKind = 'travel' | 'discount' | 'status' | 'destination' | 'transportation' | 'accommodation' | 'activity' | 'media';
type DeletableKind = 'destination' | 'transportation' | 'accommodation' | 'activity' | 'media';

interface PendingDelete {
  kind: DeletableKind;
  id: string;
  label: string;
}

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
  imports: [DatePipe, CurrencyPipe, IconComponent, ReactiveFormsModule, ConfirmDialog, RouterLink],
  selector: 'app-travel-details',
  styleUrl: './travel-details.css',
  templateUrl: './travel-details.html',
  changeDetection: ChangeDetectionStrategy.OnPush,

  host: { '(document:keydown)': 'onKey($event)' },

})
export class TravelDetails {
  private readonly travelService = inject(TravelService);
  private readonly destinationService = inject(DestinationService);
  private readonly transportationService = inject(TransportationService);
  private readonly accommodationService = inject(AccommodationService);
  private readonly activityService = inject(ActivityService);
  private readonly mediaService = inject(MediaService);
  private readonly feedbackService = inject(FeedbackService);
  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);
  private readonly subscriptionService = inject(SubscriptionService);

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
  protected readonly userRole = signal('');
  protected readonly subscribeBusy = signal(false);
  protected readonly subscriptionError = signal('');
  protected readonly subscriptionMessage = signal('');

  /* ----------------------------- feedback state ----------------------------- */
  protected readonly feedbackBusy = signal(false);
  protected readonly feedbackError = signal('');
  protected readonly feedbackMessage = signal('');
  protected readonly myFeedback = signal<Feedback | null>(null);
  protected readonly travelFeedback = signal<Feedback[]>([]);
  protected readonly feedbackLoading = signal(false);
  protected readonly ratingSelected = signal<FeedbackRating | null>(null);
  protected readonly feedbackComment = new FormControl('', { nonNullable: true });
  private readonly refreshTick = signal(0);

  protected readonly collapsed = signal<ReadonlySet<string>>(new Set());
  protected readonly lightbox = signal<number | null>(null);
  protected readonly skeletons = [0, 1, 2];
  protected readonly editor = signal<EditorKind | null>(null);
  protected readonly editorMode = signal<'create' | 'edit'>('create');
  protected readonly editorId = signal<string | null>(null);
  protected readonly editorDestinationId = signal<string | null>(null);
  protected readonly editorSaving = signal(false);
  protected readonly editorError = signal('');
  protected readonly mediaFiles = signal<File[]>([]);
  protected readonly pendingDelete = signal<PendingDelete | null>(null);
  protected readonly deleteSaving = signal(false);
  protected readonly transportTypes = Object.values(TransportType);
  protected readonly travelStatuses = Object.values(TravelStatus);

  protected readonly travelForm = new FormGroup({
    title: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    description: new FormControl('', { nonNullable: true }),
    startDate: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    endDate: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    basePrice: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
  });
  protected readonly discountForm = new FormGroup({
    discountPercent: new FormControl(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0), Validators.max(100)],
    }),
  });
  protected readonly statusForm = new FormGroup({
    status: new FormControl<TravelStatus>(TravelStatus.DRAFT, { nonNullable: true }),
  });
  protected readonly destinationForm = new FormGroup({
    city: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    country: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    arrivalDate: new FormControl('', { nonNullable: true }),
    departureDate: new FormControl('', { nonNullable: true }),
    position: new FormControl<number | null>(null),
  });
  protected readonly transportationForm = new FormGroup({
    type: new FormControl<TransportType>(TransportType.FLIGHT, { nonNullable: true }),
    origin: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    destination: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    departureTime: new FormControl('', { nonNullable: true }),
    arrivalTime: new FormControl('', { nonNullable: true }),
    price: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
  });
  protected readonly accommodationForm = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    address: new FormControl('', { nonNullable: true }),
    checkIn: new FormControl('', { nonNullable: true }),
    checkOut: new FormControl('', { nonNullable: true }),
    price: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
  });
  protected readonly activityForm = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    description: new FormControl('', { nonNullable: true }),
    activityDate: new FormControl('', { nonNullable: true }),
    price: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
    optional: new FormControl(false, { nonNullable: true }),
  });

  /* ----------------------------- derived ----------------------------- */
  protected readonly images = computed(() => this.travel()?.images ?? []);
  protected readonly mosaic = computed(() => this.images().slice(0, 5));
  protected readonly extraImages = computed(() => Math.max(0, this.images().length - 5));
  protected readonly canSubscribe = computed(() =>
    !this.canEdit()
    && this.travel()?.status === TravelStatus.PUBLISHED
    && ['TRAVELER', 'TRAVEL_MANAGER'].includes(this.userRole()),
  );

  /** Whether the signed-in traveler can submit feedback for this travel. */
  protected readonly canGiveFeedback = computed(() => {
    const t = this.travel();
    if (!t || this.canEdit()) return false;
    if (this.userRole() !== 'TRAVELER') return false;
    if (t.status === TravelStatus.CANCELLED) return false;
    if (this.myFeedback()) return false;
    // Travel must have ended before today
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const endDate = new Date(t.endDate);
    endDate.setHours(0, 0, 0, 0);
    if (endDate >= today) return false;
    // Must have a confirmed subscription
    return this.subscriptions().some(
      (s) => s.travelId === t.id && s.status === 'CONFIRMED',
    );
  });

  /** Feedback form visibility toggle (traveler only). */
  protected readonly showFeedbackForm = signal(false);

  /** The traveler's own subscriptions, loaded for eligibility checks. */
  protected readonly subscriptions = signal<TravelSubscription[]>([]);

  /** Star rating UI values. */
  protected readonly ratingStars: FeedbackRating[] = [1, 2, 3, 4, 5];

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
    this.authService.getMe().subscribe({
      next: (user) => this.userRole.set(user.role),
      error: () => this.subscriptionError.set('We could not verify your account. Refresh and try again.'),
    });

    // Load the signed-in user's subscriptions for feedback eligibility checks.
    this.subscriptionService.listMine().subscribe({
      next: (subs) => this.subscriptions.set(subs),
      error: () => this.subscriptions.set([]),
    });

    toObservable(computed(() => ({ id: this.travelId(), tick: this.refreshTick() })))
      .pipe(
        tap(() => {
          this.loading.set(true);
          this.error.set('none');
          this.feedbackLoading.set(true);
          this.feedbackError.set('');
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
        if (res) {
          this.loadMyFeedback(res.id);
          if (this.canEdit()) {
            this.loadTravelFeedback(res.id);
          }
        }
        this.feedbackLoading.set(false);
      });
  }

  /* ----------------------------- feedback actions ----------------------------- */
  private loadMyFeedback(travelId: string): void {
    if (!this.canGiveFeedback()) return;
    this.feedbackService.getMyFeedback().subscribe({
      next: (feedback) => {
        const own = feedback.find((f) => f.travelId === travelId);
        this.myFeedback.set(own ?? null);
      },
      error: () => this.myFeedback.set(null),
    });
  }

  private loadTravelFeedback(travelId: string): void {
    this.feedbackService.getTravelFeedback(travelId).subscribe({
      next: (feedback) => this.travelFeedback.set(feedback),
      error: () => this.travelFeedback.set([]),
    });
  }

  protected selectRating(rating: FeedbackRating): void {
    if (this.feedbackBusy()) return;
    this.ratingSelected.set(rating);
    this.feedbackError.set('');
  }

  protected isRatingSelected(rating: FeedbackRating): boolean {
    return this.ratingSelected() === rating;
  }

  protected onFeedbackInput(event: Event): void {
    const target = event.target as HTMLTextAreaElement | null;
    if (target) {
      this.feedbackComment.setValue(target.value);
    }
    this.feedbackError.set('');
  }

  protected submitFeedback(): void {
    const travel = this.travel();
    if (!travel || !this.canGiveFeedback() || this.feedbackBusy()) return;

    const rating = this.ratingSelected();
    const comment = this.feedbackComment.value.trim();
    if (!rating || !comment) {
      this.feedbackError.set('Please select a rating and add a comment.');
      return;
    }

    // Find the confirmed subscription for this travel.
    const subscription = this.subscriptions().find(
      (s) => s.travelId === travel.id && s.status === 'CONFIRMED',
    );
    if (!subscription) {
      this.feedbackError.set('You need a confirmed subscription to submit feedback.');
      return;
    }

    this.feedbackBusy.set(true);
    this.feedbackError.set('');
    this.feedbackMessage.set('');

    const request: CreateFeedbackRequest = {
      subscriptionId: subscription.id,
      rating,
      comment,
    };

    this.feedbackService.createFeedback(travel.id, request).subscribe({
      next: (created) => {
        this.feedbackBusy.set(false);
        this.myFeedback.set(created);
        this.showFeedbackForm.set(false);
        this.feedbackComment.setValue('');
        this.ratingSelected.set(null);
        this.feedbackMessage.set('Thank you for your feedback!');
        this.refreshTick.update((n) => n + 1);
      },
      error: (error: HttpErrorResponse) => {
        this.feedbackBusy.set(false);
        if (error.status === 409) {
          this.feedbackError.set('You have already submitted feedback for this travel.');
          this.myFeedback.set(null); // will be refreshed on next load
        } else if (error.status === 400) {
          this.feedbackError.set('This travel is not open for feedback.');
        } else if (error.status === 403) {
          this.feedbackError.set('You are not allowed to submit feedback for this travel.');
        } else {
          this.feedbackError.set('We could not submit your feedback. Please try again.');
        }
      },
    });
  }

  protected cancelFeedbackForm(): void {
    this.showFeedbackForm.set(false);
    this.feedbackComment.setValue('');
    this.ratingSelected.set(null);
    this.feedbackError.set('');
  }

  protected toggleFeedbackForm(): void {
    if (!this.canGiveFeedback()) return;
    this.showFeedbackForm.update((v) => !v);
    if (this.showFeedbackForm()) {
      this.feedbackError.set('');
      this.feedbackMessage.set('');
    }
  }
  protected subscribeToTravel(): void {
    const travel = this.travel();
    if (!travel || !this.canSubscribe() || this.subscribeBusy()) return;

    this.subscribeBusy.set(true);
    this.subscriptionError.set('');
    this.subscriptionMessage.set('');
    this.subscriptionService.subscribeToTravel(travel.id).subscribe({
      next: () => {
        this.subscribeBusy.set(false);
        this.subscriptionMessage.set(
          'Your place is held. Check your profile to view this submission and its payment status.',
        );
      },
      error: (error: HttpErrorResponse) => {
        this.subscribeBusy.set(false);
        this.subscriptionError.set(
          error.status === 409
            ? 'You already have an active submission, or this travel is full.'
            : error.status === 400
              ? 'This travel is not currently open for submissions.'
              : 'We could not submit your request. Please try again.',
        );
      },
    });
  }

  protected openTravelEditor(): void {
    const t = this.travel();
    if (!t || !this.canEdit()) return;
    this.travelForm.reset({
      title: t.title,
      description: t.description,
      startDate: t.startDate,
      endDate: t.endDate,
      basePrice: t.basePrice,
    });
    this.openEditor('travel', 'edit', t.id);
  }

  protected openDiscountEditor(): void {
    const t = this.travel();
    if (!t || !this.canEdit()) return;
    this.discountForm.reset({ discountPercent: t.discountPercent });
    this.openEditor('discount', 'edit', t.id);
  }

  protected openStatusEditor(): void {
    const t = this.travel();
    if (!t || !this.canEdit()) return;
    this.statusForm.reset({ status: t.status });
    this.openEditor('status', 'edit', t.id);
  }

  protected openDestinationEditor(destination?: DestinationResponse): void {
    this.destinationForm.reset(destination
      ? {
          city: destination.city,
          country: destination.country,
          arrivalDate: destination.arrivalDate ?? '',
          departureDate: destination.departureDate ?? '',
          position: destination.position,
        }
      : { city: '', country: '', arrivalDate: '', departureDate: '', position: null });
    this.openEditor('destination', destination ? 'edit' : 'create', destination?.id ?? null);
  }

  protected openTransportationEditor(transportation?: TransportationResponse): void {
    this.transportationForm.reset(transportation
      ? {
          type: transportation.type,
          origin: transportation.origin,
          destination: transportation.destination,
          departureTime: transportation.departureTime ? transportation.departureTime.slice(0, 16) : '',
          arrivalTime: transportation.arrivalTime ? transportation.arrivalTime.slice(0, 16) : '',
          price: transportation.price,
        }
      : {
          type: TransportType.FLIGHT,
          origin: '',
          destination: '',
          departureTime: '',
          arrivalTime: '',
          price: 0,
        });
    this.openEditor('transportation', transportation ? 'edit' : 'create', transportation?.id ?? null);
  }

  protected openAccommodationEditor(destinationId: string, accommodation?: AccommodationResponse): void {
    this.accommodationForm.reset(accommodation
      ? {
          name: accommodation.name,
          address: accommodation.address ?? '',
          checkIn: accommodation.checkIn ?? '',
          checkOut: accommodation.checkOut ?? '',
          price: accommodation.price,
        }
      : { name: '', address: '', checkIn: '', checkOut: '', price: 0 });
    this.openEditor('accommodation', accommodation ? 'edit' : 'create', accommodation?.id ?? null);
    this.editorDestinationId.set(destinationId);
  }

  protected openActivityEditor(destinationId: string, activity?: ActivityResponse): void {
    this.activityForm.reset(activity
      ? {
          name: activity.name,
          description: activity.description ?? '',
          activityDate: activity.activityDate ?? '',
          price: activity.price,
          optional: activity.optional,
        }
      : { name: '', description: '', activityDate: '', price: 0, optional: false });
    this.openEditor('activity', activity ? 'edit' : 'create', activity?.id ?? null);
    this.editorDestinationId.set(destinationId);
  }

  protected openMediaEditor(): void {
    this.mediaFiles.set([]);
    this.openEditor('media', 'create');
  }

  protected closeEditor(): void {
    if (this.editorSaving()) return;
    this.editor.set(null);
    this.editorError.set('');
  }

  protected onMediaFiles(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.mediaFiles.set(Array.from(input.files ?? []));
  }

  protected submitEditor(event: SubmitEvent): void {
    event.preventDefault();

    const kind = this.editor();
    if (!kind) return;

    this.editorError.set('');
    let valid = true;
    if (kind === 'travel') valid = this.travelForm.valid;
    if (kind === 'discount') valid = this.discountForm.valid;
    if (kind === 'status') valid = this.statusForm.valid;
    if (kind === 'destination') valid = this.destinationForm.valid;
    if (kind === 'transportation') valid = this.transportationForm.valid;
    if (kind === 'accommodation') valid = this.accommodationForm.valid;
    if (kind === 'activity') valid = this.activityForm.valid;
    if (kind === 'media') valid = this.mediaFiles().length > 0;

    if (!valid) {
      this.editorError.set('Please complete all required fields with valid values.');
      return;
    }

    const t = this.travel();
    if (!t) return;
    this.editorSaving.set(true);

    let operation: Observable<unknown>;
    if (kind === 'travel') {
      const v = this.travelForm.getRawValue();
      if (v.endDate < v.startDate) {
        this.editorSaving.set(false);
        this.editorError.set('End date must be on or after the start date.');
        return;
      }
      const request: UpdateTravelRequest = {
        title: v.title.trim(),
        description: v.description.trim(),
        startDate: v.startDate,
        endDate: v.endDate,
        basePrice: v.basePrice,
      };
      operation = this.travelService.update(t.id, request);
    } else if (kind === 'discount') {
      operation = this.travelService.discountTravel(t.id, this.discountForm.getRawValue());
    } else if (kind === 'status') {
      operation = this.travelService.changeStatus(t.id, this.statusForm.getRawValue());
    } else if (kind === 'destination') {
      const v = this.destinationForm.getRawValue();
      const request: CreateDestinationRequest = {
        city: v.city.trim(),
        country: v.country.trim(),
        arrivalDate: v.arrivalDate || undefined,
        departureDate: v.departureDate || undefined,
        position: v.position,
      };
      operation = this.editorMode() === 'edit'
        ? this.destinationService.update(request, this.editorId()!)
        : this.destinationService.create(request, t.id);
    } else if (kind === 'transportation') {
      const v = this.transportationForm.getRawValue();
      const request: CreateTransportationRequest = {
        type: v.type,
        origin: v.origin.trim(),
        destination: v.destination.trim(),
        departureTime: v.departureTime ? new Date(v.departureTime).toISOString() : undefined,
        arrivalTime: v.arrivalTime ? new Date(v.arrivalTime).toISOString() : undefined,
        price: v.price,
      };
      operation = this.editorMode() === 'edit'
        ? this.transportationService.update(request, this.editorId()!)
        : this.transportationService.create(request, t.id);
    } else if (kind === 'accommodation') {
      const v = this.accommodationForm.getRawValue();
      const request: CreateAccommodationRequest = {
        name: v.name.trim(),
        address: v.address.trim() || undefined,
        checkIn: v.checkIn || undefined,
        checkOut: v.checkOut || undefined,
        price: v.price,
      };
      operation = this.editorMode() === 'edit'
        ? this.accommodationService.update(request, this.editorId()!)
        : this.accommodationService.create(request, this.editorDestinationId()!);
    } else if (kind === 'activity') {
      const v = this.activityForm.getRawValue();
      const request: CreateActivityRequest = {
        name: v.name.trim(),
        description: v.description.trim() || undefined,
        activityDate: v.activityDate || undefined,
        price: v.price,
        optional: v.optional,
      };
      operation = this.editorMode() === 'edit'
        ? this.activityService.update(request, this.editorId()!)
        : this.activityService.create(request, this.editorDestinationId()!);
    } else {
      operation = this.mediaService.create({ travelId: t.id, media: this.mediaFiles() });
    }

    operation.subscribe({
      next: () => {
        this.editorSaving.set(false);
        this.editor.set(null);
        this.refresh();
      },
      error: () => {
        this.editorSaving.set(false);
      },
    });
  }

  protected deleteEntity(kind: DeletableKind, id: string): void {
    if (!this.canEdit()) return;
    const label = kind === 'media' ? 'photo' : kind;
    this.pendingDelete.set({ kind, id, label });
  }

  protected cancelDelete(): void {
    if (this.deleteSaving()) return;
    this.pendingDelete.set(null);
  }

  protected confirmDelete(): void {
    const pending = this.pendingDelete();
    if (!pending || this.deleteSaving()) return;

    let operation: Observable<unknown> | undefined;
    if (pending.kind === 'destination') operation = this.destinationService.delete(pending.id);
    if (pending.kind === 'transportation') operation = this.transportationService.delete(pending.id);
    if (pending.kind === 'accommodation') operation = this.accommodationService.delete(pending.id);
    if (pending.kind === 'activity') operation = this.activityService.delete(pending.id);
    if (pending.kind === 'media') operation = this.mediaService.delete(pending.id);

    if (!operation) return;
    this.deleteSaving.set(true);
    operation.subscribe({
      next: () => {
        this.deleteSaving.set(false);
        this.pendingDelete.set(null);
        this.refresh();
      },
      error: () => this.deleteSaving.set(false),
    });
  }

  private openEditor(kind: EditorKind, mode: 'create' | 'edit', id: string | null = null): void {
    this.editorMode.set(mode);
    this.editorId.set(id);
    this.editorDestinationId.set(null);
    this.editorError.set('');
    this.editor.set(kind);
  }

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
