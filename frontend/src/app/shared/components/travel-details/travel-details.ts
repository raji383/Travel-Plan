import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { TransportationResponse, TransportType } from '../../models/transportation';
import {  TravelDetailResponse, TravelStatus, UpdateTravelRequest } from '../../models/travel';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { IconComponent, IconName } from './icons';
import { CreateDestinationRequest, DestinationResponse } from '../../models/destination';
import { AccommodationResponse, CreateAccommodationRequest } from '../../models/accommodation';
import { ActivityResponse, CreateActivityRequest } from '../../models/activity';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, Observable, of, switchMap, tap } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { TravelService } from '../../../core/services/travel-service';
import { DestinationService } from '../../../core/services/destination-service';
import { TransportationService } from '../../../core/services/transportation-service';
import { AccommodationService } from '../../../core/services/accommodation-service';
import { ActivityService } from '../../../core/services/activity-service';
import { MediaService } from '../../../core/services/media-service';
import { Router } from '@angular/router';
import { CreateTransportationRequest } from '../../models/transportation';
import { ConfirmDialog } from '../confirm-dialog/confirm-dialog';
import { TravelFeedback } from '../travel-feedback/travel-feedback';
import { AuthService } from '../../../core/services/auth.service';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { CheckoutPaymentService } from '../../../core/services/checkout-payment.service';
import { CheckoutRedirectService } from '../../../core/services/checkout-redirect.service';
import { CheckoutPaymentMethod, PaymentProvider } from '../../models/payment';
import { RouterLink } from '@angular/router';
import { TravelSubscription } from '../../models/subscription';
import { ReportForm } from '../report-form/report-form';
import { ManagerTravelerProfile } from '../../models/subscription';
import { FeedbackService } from '../../../core/services/feedback.service';
import { Feedback } from '../../models/feedback';

interface TravelerProfilePanel {
  subscription: TravelSubscription;
  profile: ManagerTravelerProfile | null;
  feedback: Feedback[];
}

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
  ['#6025eb', '#7c3aed'],
  ['#a95ef5', '#6025eb'],
  ['#14b8a6', '#6025eb'],
  ['#f59e0b', '#ef4444'],
  ['#8e63f1', '#ec4899'],
  ['#10b981', '#a95ef5'],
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
  imports: [DatePipe, CurrencyPipe, IconComponent, ReactiveFormsModule, ConfirmDialog, TravelFeedback, RouterLink, ReportForm],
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
  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly feedbackService = inject(FeedbackService);
  private readonly checkoutPaymentService = inject(CheckoutPaymentService);
  private readonly checkoutRedirect = inject(CheckoutRedirectService);

  /** Travel id. With `withComponentInputBinding()` it binds straight from the route param `:travelId`. */
  readonly travelId = input.required<string>();
  readonly canEdit = input(false);
  /** Separate from `canEdit`: allows viewing all reviews without editing the travel. */
  readonly canViewFeedback = input(false);
  readonly backUrl = input<string | null>(null);

  /** Hooks for the next step (edit / add dialogs). */
  readonly back = output<void>();
  readonly edit = output<TravelDetailResponse>();

  /* ------------------------------ state ------------------------------ */
  protected readonly travel = signal<TravelDetailResponse | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<LoadError>('none');
  protected readonly userRole = signal('');
  protected readonly userId = signal('');
  protected readonly subscribeBusy = signal(false);
  protected readonly subscriptionError = signal('');
  protected readonly subscriptionMessage = signal('');
  protected readonly pendingSubscription = signal<TravelSubscription | null>(null);
  protected readonly subscriptionStatusLoaded = signal(false);
  protected readonly paymentBusy = signal(false);
  protected readonly paymentError = signal('');
  protected readonly subscribers = signal<TravelSubscription[]>([]);
  protected readonly subscribersLoading = signal(false);
  protected readonly subscribersError = signal('');
  protected readonly cancellingSubscriptionId = signal<string | null>(null);
  protected readonly travelerProfile = signal<TravelerProfilePanel | null>(null);
  protected readonly travelerProfileLoading = signal(false);
  protected readonly travelerProfileError = signal('');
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
  protected readonly checkoutPaymentMethods = CheckoutPaymentMethod;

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
    && ['ADMIN', 'TRAVELER', 'TRAVEL_MANAGER'].includes(this.userRole()),
  );
  protected readonly canManageSubscribers = computed(() => {
    const travel = this.travel();
    if (!this.canEdit() || !travel) return false;
    return this.userRole() === 'ADMIN'
      || (this.userRole() === 'TRAVEL_MANAGER' && this.userId() === travel.createdBy);
  });
  protected readonly canViewSubscriberProfile = computed(() => {
    const travel = this.travel();
    return this.canManageSubscribers()
      && this.userRole() === 'TRAVEL_MANAGER'
      && !!travel
      && this.userId() === travel.createdBy;
  });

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
      next: (user) => {
        this.userRole.set(user.role);
        this.userId.set(user.id);
        const travel = this.travel();
        if (travel && this.canManageSubscribers()) this.loadSubscribers(travel.id);
        if (['TRAVELER', 'TRAVEL_MANAGER'].includes(user.role)) {
          if (travel) this.loadExistingSubscription(travel.id);
        } else {
          this.subscriptionStatusLoaded.set(true);
        }
      },
      error: () => this.subscriptionError.set('We could not verify your account. Refresh and try again.'),
    });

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
        this.subscribers.set([]);
        this.subscribersError.set('');
        if (res && this.canManageSubscribers()) this.loadSubscribers(res.id);
        if (res && ['TRAVELER', 'TRAVEL_MANAGER'].includes(this.userRole())) {
          this.loadExistingSubscription(res.id);
        }
      });
  }

  protected canCancelSubscriber(): boolean {
    const travel = this.travel();
    return !!travel && new Date(`${travel.endDate}T23:59:59`).getTime() >= Date.now();
  }

  protected loadSubscribers(travelId = this.travel()?.id): void {
    if (!travelId || !this.canManageSubscribers()) return;
    this.subscribersLoading.set(true);
    this.subscribersError.set('');
    this.subscriptionService.listForTravel(travelId).subscribe({
      next: (items) => { this.subscribers.set(items); this.subscribersLoading.set(false); },
      error: () => {
        this.subscribers.set([]);
        this.subscribersLoading.set(false);
        this.subscribersError.set('We could not load subscribers for this travel.');
      },
    });
  }

  protected cancelSubscriber(subscription: TravelSubscription): void {
    if (!this.canManageSubscribers() || !this.canCancelSubscriber() || this.cancellingSubscriptionId()) return;
    this.cancellingSubscriptionId.set(subscription.id);
    this.subscriptionService.cancel(subscription.id).subscribe({
      next: (updated) => {
        this.subscribers.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.cancellingSubscriptionId.set(null);
      },
      error: () => {
        this.subscribersError.set('We could not cancel this subscription. Please try again.');
        this.cancellingSubscriptionId.set(null);
      },
    });
  }

  protected openTravelerProfile(subscription: TravelSubscription): void {
    if (!this.canViewSubscriberProfile()) return;
    this.travelerProfile.set({ subscription, profile: null, feedback: [] });
    this.travelerProfileLoading.set(true);
    this.travelerProfileError.set('');
    forkJoin({
      profile: this.subscriptionService.getManagerTravelerProfile(subscription.travelId, subscription.travelerId),
      feedback: this.feedbackService.getManagerTravelerFeedback(subscription.travelerId).pipe(catchError(() => of([] as Feedback[]))),
    }).subscribe({
      next: ({ profile, feedback }) => {
        this.travelerProfile.set({ subscription, profile, feedback });
        this.travelerProfileLoading.set(false);
      },
      error: () => {
        this.travelerProfileError.set('We could not load this traveler profile.');
        this.travelerProfileLoading.set(false);
      },
    });
  }

  protected closeTravelerProfile(): void {
    this.travelerProfile.set(null);
    this.travelerProfileError.set('');
  }

  private loadExistingSubscription(travelId: string): void {
    this.subscriptionStatusLoaded.set(false);
    this.subscriptionService.listMine().subscribe({
      next: (subscriptions) => {
        const active = subscriptions
          .filter((subscription) => subscription.travelId === travelId
            && ['PENDING_PAYMENT', 'CONFIRMED'].includes(subscription.status))
          .sort((a, b) => b.createdAt.localeCompare(a.createdAt))[0] ?? null;
        this.pendingSubscription.set(active);
        if (active?.status === 'PENDING_PAYMENT') {
          this.subscriptionMessage.set('Your place is held for 15 minutes.');
        }
        this.subscriptionStatusLoaded.set(true);
      },
      error: () => {
        this.subscriptionStatusLoaded.set(true);
      },
    });
  }

  /* ----------------------------- actions ----------------------------- */
  protected subscribeToTravel(): void {
    const travel = this.travel();
    if (!travel || !this.canSubscribe() || this.subscribeBusy()) return;

    this.subscribeBusy.set(true);
    this.subscriptionError.set('');
    this.subscriptionMessage.set('');
    this.subscriptionService.subscribeToTravel(travel.id).subscribe({
      next: (subscription) => {
        this.subscribeBusy.set(false);
        this.pendingSubscription.set(subscription);
        this.subscriptionMessage.set('Your place is held for 15 minutes.');
      },
      error: (error: HttpErrorResponse) => {
        this.subscribeBusy.set(false);
        const backendMessage = error.error && typeof error.error.message === 'string'
          ? error.error.message.trim()
          : '';
        this.subscriptionError.set(backendMessage || (
          error.status === 409
            ? 'You already have an active submission, or this travel is full.'
            : error.status === 400
              ? 'This travel is not currently open for submissions.'
              : error.status === 0
                ? 'Travel service is unreachable. Check your connection and try again.'
                : 'We could not submit your request. Please try again.'
        ));
      },
    });
  }

  protected startPayment(method: CheckoutPaymentMethod): void {
    const subscription = this.pendingSubscription();
    if (!subscription || this.paymentBusy()) return;

    this.paymentBusy.set(true);
    this.paymentError.set('');
    this.checkoutPaymentService.create({
      subscriptionId: subscription.id,
      method,
      provider: PaymentProvider.PAYPAL,
    }).subscribe({
      next: (payment) => {
        if (!payment.approveUrl) {
          this.paymentError.set('PayPal did not return a checkout link. Please choose a payment method and try again.');
          this.paymentBusy.set(false);
          return;
        }
        this.checkoutRedirect.go(payment.approveUrl);
      },
      error: (error: HttpErrorResponse) => {
        const backendMessage = error.error && typeof error.error.message === 'string'
          ? error.error.message.trim()
          : '';
        this.paymentError.set(backendMessage || (
          error.status === 0
            ? 'Payment service is unreachable. Check your connection and try again.'
            : error.status === 401 || error.status === 403
              ? 'Your session may have expired. Sign in and try again.'
              : error.status >= 500
                ? 'The payment service is temporarily unavailable. Please try again.'
                : 'We could not start checkout. Please try again.'
        ));
        this.paymentBusy.set(false);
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
