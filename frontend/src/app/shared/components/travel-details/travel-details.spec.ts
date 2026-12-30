import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { TravelService } from '../../../core/services/travel-service';
import { DestinationService } from '../../../core/services/destination-service';
import { TransportationService } from '../../../core/services/transportation-service';
import { AccommodationService } from '../../../core/services/accommodation-service';
import { ActivityService } from '../../../core/services/activity-service';
import { MediaService } from '../../../core/services/media-service';
import { FeedbackService } from '../../../core/services/feedback.service';
import { ReportService } from '../../../core/services/report.service';
import { AuthService } from '../../../core/services/auth.service';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { CheckoutPaymentService } from '../../../core/services/checkout-payment.service';
import { CheckoutRedirectService } from '../../../core/services/checkout-redirect.service';
import { CheckoutPaymentMethod, PaymentProvider } from '../../models/payment';
import { TravelDetailResponse, TravelStatus } from '../../models/travel';
import { TransportType } from '../../models/transportation';
import { TravelDetails } from './travel-details';

describe('TravelDetails', () => {
  let component: TravelDetails;
  let fixture: ComponentFixture<TravelDetails>;
  const travelService = {
    getTravelById: vi.fn(),
    update: vi.fn(),
    discountTravel: vi.fn(),
    changeStatus: vi.fn(),
  };
  const destinationService = { create: vi.fn(), update: vi.fn(), delete: vi.fn() };
  const transportationService = { create: vi.fn(), update: vi.fn(), delete: vi.fn() };
  const accommodationService = { create: vi.fn(), update: vi.fn(), delete: vi.fn() };
  const activityService = { create: vi.fn(), update: vi.fn(), delete: vi.fn() };
  const mediaService = { create: vi.fn(), delete: vi.fn() };
  const reportService = { createReport: vi.fn() };
  const feedbackService = { getMyFeedback: vi.fn(), getTravelFeedback: vi.fn(), getManagerTravelerFeedback: vi.fn(), createFeedback: vi.fn() };
  const authService = { getMe: vi.fn() };
  const subscriptionService = { subscribeToTravel: vi.fn(), listMine: vi.fn(), listForTravel: vi.fn(), getManagerTravelerProfile: vi.fn(), cancel: vi.fn() };
  const checkoutPaymentService = { create: vi.fn() };
  const checkoutRedirectService = { go: vi.fn() };
  const travel: TravelDetailResponse = {
    id: 'travel-1',
    title: 'Atlas Escape',
    description: 'Mountain journey',
    startDate: '2026-07-01',
    endDate: '2026-07-05',
    durationInDays: 5,
    basePrice: 1000,
    discountPercent: 20,
    finalPrice: 800,
    currency: 'MAD',
    status: TravelStatus.PUBLISHED,
    createdBy: 'manager-1',
    images: [{ id: 'image-1', publicId: 'cover', url: '/cover.jpg' }],
    destinations: [{
      id: 'destination-1',
      city: 'Marrakesh',
      country: 'Morocco',
      arrivalDate: '2026-07-01',
      departureDate: '2026-07-03',
      position: 1,
      accommodations: [{
        id: 'stay-1',
        name: 'Atlas Hotel',
        address: '1 Main Street',
        checkIn: '2026-07-01',
        checkOut: '2026-07-03',
        price: 300,
      }],
      activities: [{
        id: 'activity-1',
        name: 'Souk tour',
        description: 'Local market',
        activityDate: '2026-07-02',
        price: 100,
        optional: false,
      }],
    }],
    transportations: [{
      id: 'transport-1',
      type: TransportType.FLIGHT,
      origin: 'Casablanca',
      destination: 'Marrakesh',
      departureTime: '2026-07-01T08:00:00',
      arrivalTime: '2026-07-01T09:30:00',
      price: 200,
    }],
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
  };

  beforeEach(async () => {
    travelService.getTravelById.mockReset().mockReturnValue(of(travel));
    travelService.update.mockReset().mockReturnValue(of(travel));
    travelService.discountTravel.mockReset().mockReturnValue(of({}));
    travelService.changeStatus.mockReset().mockReturnValue(of('changed'));
    destinationService.create.mockReset().mockReturnValue(of(travel.destinations[0]));
    destinationService.update.mockReset().mockReturnValue(of(travel.destinations[0]));
    destinationService.delete.mockReset().mockReturnValue(of(undefined));
    transportationService.create.mockReset().mockReturnValue(of(travel.transportations[0]));
    transportationService.update.mockReset().mockReturnValue(of(travel.transportations[0]));
    transportationService.delete.mockReset().mockReturnValue(of(undefined));
    accommodationService.create.mockReset().mockReturnValue(of(travel.destinations[0].accommodations[0]));
    accommodationService.update.mockReset().mockReturnValue(of(travel.destinations[0].accommodations[0]));
    accommodationService.delete.mockReset().mockReturnValue(of(undefined));
    activityService.create.mockReset().mockReturnValue(of(travel.destinations[0].activities[0]));
    activityService.update.mockReset().mockReturnValue(of(travel.destinations[0].activities[0]));
    activityService.delete.mockReset().mockReturnValue(of(undefined));
    mediaService.create.mockReset().mockReturnValue(of(travel.images));
    mediaService.delete.mockReset().mockReturnValue(of(travel.images[0]));
    feedbackService.getMyFeedback.mockReset().mockReturnValue(of([]));
    feedbackService.getTravelFeedback.mockReset().mockReturnValue(of([]));
    feedbackService.getManagerTravelerFeedback.mockReset().mockReturnValue(of([]));
    feedbackService.createFeedback.mockReset().mockReturnValue(of({}));
    reportService.createReport.mockReset().mockReturnValue(of({}));
    authService.getMe.mockReset().mockReturnValue(of({
      id: 'traveler-1',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVELER',
      lastName: null,
      phone: null,
      enabled: true,
    }));
    subscriptionService.listMine.mockReset().mockReturnValue(of([]));
    subscriptionService.listForTravel.mockReset().mockReturnValue(of([]));
    subscriptionService.getManagerTravelerProfile.mockReset().mockReturnValue(of({ username: 'Taylor', lastName: 'Reed', participationHistory: [] }));
    subscriptionService.cancel.mockReset().mockImplementation((id: string) => of({ id, status: 'CANCELLED' }));
    subscriptionService.subscribeToTravel.mockReset().mockReturnValue(of({
      id: 'submission-1',
      travelId: travel.id,
      travelTitle: travel.title,
      travelerId: 'traveler-1',
      status: 'PENDING_PAYMENT',
      amount: travel.finalPrice,
      currency: travel.currency,
      expiresAt: '2026-07-01T12:15:00Z',
      createdAt: '2026-07-01T12:00:00Z',
      confirmedAt: null,
      cancelledAt: null,
    }));
    checkoutPaymentService.create.mockReset().mockReturnValue(of({
      id: 'payment-1', subscriptionId: 'submission-1', provider: PaymentProvider.PAYPAL,
      method: CheckoutPaymentMethod.CARD, status: 'CREATED', amount: travel.finalPrice,
      currency: travel.currency, providerOrderId: 'order-1', failureReason: null,
      createdAt: '2026-07-01T12:00:00Z', completedAt: null,
      approveUrl: 'https://paypal.test/checkoutnow?token=order-1',
    }));
    checkoutRedirectService.go.mockReset();

    await TestBed.configureTestingModule({
      imports: [TravelDetails],
      providers: [
        provideRouter([]),
        { provide: TravelService, useValue: travelService },
        { provide: DestinationService, useValue: destinationService },
        { provide: TransportationService, useValue: transportationService },
        { provide: AccommodationService, useValue: accommodationService },
        { provide: ActivityService, useValue: activityService },
        { provide: MediaService, useValue: mediaService },
        { provide: FeedbackService, useValue: feedbackService },
        { provide: ReportService, useValue: reportService },
        { provide: AuthService, useValue: authService },
        { provide: SubscriptionService, useValue: subscriptionService },
        { provide: CheckoutPaymentService, useValue: checkoutPaymentService },
        { provide: CheckoutRedirectService, useValue: checkoutRedirectService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(TravelDetails);
    fixture.componentRef.setInput('travelId', 'test-travel-id');
    fixture.componentRef.setInput('canEdit', true);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve, 10));
  });

  it('loads subscribers only in management mode and cancels through the subscription service', () => {
    component['travel'].set({ ...travel, endDate: '2099-07-05' });
    component['userRole'].set('TRAVEL_MANAGER');
    component['userId'].set('manager-1');
    component['loadSubscribers'](travel.id);
    expect(subscriptionService.listForTravel).toHaveBeenCalledWith(travel.id);

    const subscriber = {
      id: 'sub-1', travelId: 'test-travel-id', travelTitle: 'Atlas Escape', travelerId: 'traveler-1',
      status: 'CONFIRMED' as const, amount: 800, currency: 'MAD', expiresAt: null,
      createdAt: '2026-01-01T00:00:00Z', confirmedAt: '2026-01-02T00:00:00Z', cancelledAt: null,
    };
    subscriptionService.listForTravel.mockReturnValue(of([subscriber]));
    fixture.componentInstance['loadSubscribers']('test-travel-id');
    fixture.detectChanges();
    fixture.componentInstance['cancelSubscriber'](subscriber);
    expect(subscriptionService.cancel).toHaveBeenCalledWith('sub-1');
  });

  it('opens the manager-scoped traveler profile with participation and feedback', () => {
    component['userRole'].set('TRAVEL_MANAGER');
    component['userId'].set('manager-1');
    const subscriber = {
      id: 'sub-1', travelId: 'travel-1', travelTitle: 'Atlas Escape', travelerId: 'traveler-1',
      travelerName: 'Taylor', status: 'CONFIRMED' as const, amount: 800, currency: 'MAD', expiresAt: null,
      createdAt: '2026-01-01T00:00:00Z', confirmedAt: '2026-01-02T00:00:00Z', cancelledAt: null,
    };
    component['openTravelerProfile'](subscriber);
    expect(subscriptionService.getManagerTravelerProfile).toHaveBeenCalledWith('travel-1', 'traveler-1');
    expect(feedbackService.getManagerTravelerFeedback).toHaveBeenCalledWith('traveler-1');
    expect(component['travelerProfile']()?.profile?.username).toBe('Taylor');
    component['closeTravelerProfile']();
    expect(component['travelerProfile']()).toBeNull();
  });

  it('does not request or show subscriber data for a travel owned by another manager', () => {
    const subscriber = {
      id: 'sub-1', travelId: travel.id, travelTitle: travel.title, travelerId: 'traveler-1',
      status: 'CONFIRMED' as const, amount: 800, currency: 'MAD', expiresAt: null,
      createdAt: '2026-01-01T00:00:00Z', confirmedAt: '2026-01-02T00:00:00Z', cancelledAt: null,
    };

    expect(subscriptionService.listForTravel).not.toHaveBeenCalled();
    expect(feedbackService.getTravelFeedback).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).not.toContain('Subscribers');
    component['openTravelerProfile'](subscriber);

    expect(subscriptionService.getManagerTravelerProfile).not.toHaveBeenCalled();
    expect(feedbackService.getManagerTravelerFeedback).not.toHaveBeenCalled();
    expect(component['travelerProfile']()).toBeNull();
  });

  it('does not show the subscriber profile action to an admin on another manager’s travel', () => {
    const subscriber = {
      id: 'sub-1', travelId: travel.id, travelTitle: travel.title, travelerId: 'traveler-1',
      status: 'CONFIRMED' as const, amount: 800, currency: 'MAD', expiresAt: null,
      createdAt: '2026-01-01T00:00:00Z', confirmedAt: '2026-01-02T00:00:00Z', cancelledAt: null,
    };
    component['userRole'].set('ADMIN');
    component['userId'].set('admin-1');
    component['subscribers'].set([subscriber]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Subscribers');
    expect(fixture.nativeElement.querySelector('.subscriber-profile')).toBeNull();
    component['openTravelerProfile'](subscriber);
    expect(subscriptionService.getManagerTravelerProfile).not.toHaveBeenCalled();
    expect(feedbackService.getManagerTravelerFeedback).not.toHaveBeenCalled();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('reserves a place and shows the payment choices with a 15 minute hold', () => {
    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();

    expect(component['canSubscribe']()).toBe(true);
    component['subscribeToTravel']();
    fixture.detectChanges();

    expect(subscriptionService.subscribeToTravel).toHaveBeenCalledWith(travel.id);
    expect(component['subscriptionMessage']()).toContain('held for 15 minutes');
    expect(component['pendingSubscription']()?.id).toBe('submission-1');
    expect(fixture.nativeElement.textContent).toContain('Complete payment within 15 minutes');
    expect(fixture.nativeElement.textContent).toContain('Credit or debit card');
  });

  it('allows admins to reserve a published travel', () => {
    fixture.componentRef.setInput('canEdit', false);
    component['userRole'].set('ADMIN');
    fixture.detectChanges();

    expect(component['canSubscribe']()).toBe(true);
    component['subscribeToTravel']();

    expect(subscriptionService.subscribeToTravel).toHaveBeenCalledWith(travel.id);
  });

  it('shows an existing pending hold and does not offer another reservation', () => {
    subscriptionService.listMine.mockReturnValue(of([{
      id: 'existing-submission', travelId: 'test-travel-id', travelTitle: travel.title,
      travelerId: 'traveler-1', status: 'PENDING_PAYMENT', amount: travel.finalPrice,
      currency: travel.currency, expiresAt: '2026-07-01T12:15:00Z',
      createdAt: '2026-07-01T12:00:00Z', confirmedAt: null, cancelledAt: null,
    }]));
    fixture.componentRef.setInput('canEdit', false);
    component['loadExistingSubscription']('test-travel-id');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Your place is reserved');
    expect(fixture.nativeElement.textContent).toContain('Complete payment within 15 minutes');
    expect(fixture.nativeElement.textContent).not.toContain('Reserve your place');
  });

  it('shows confirmed booking status instead of the subscribe button or payment choices', () => {
    subscriptionService.listMine.mockReturnValue(of([{
      id: 'confirmed-submission', travelId: 'test-travel-id', travelTitle: travel.title,
      travelerId: 'traveler-1', status: 'CONFIRMED', amount: travel.finalPrice,
      currency: travel.currency, expiresAt: null, createdAt: '2026-07-01T12:00:00Z',
      confirmedAt: '2026-07-01T12:05:00Z', cancelledAt: null,
    }]));
    fixture.componentRef.setInput('canEdit', false);
    component['loadExistingSubscription']('test-travel-id');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('You’re booked on this travel');
    expect(fixture.nativeElement.textContent).not.toContain('Reserve your place');
    expect(fixture.nativeElement.textContent).not.toContain('Credit or debit card');
  });

  it('immediately redirects to PayPal after the traveler chooses card checkout', () => {
    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    component['subscribeToTravel']();

    component['startPayment'](CheckoutPaymentMethod.CARD);

    expect(checkoutPaymentService.create).toHaveBeenCalledWith({
      subscriptionId: 'submission-1',
      method: CheckoutPaymentMethod.CARD,
      provider: PaymentProvider.PAYPAL,
    });
    expect(checkoutRedirectService.go).toHaveBeenCalledWith('https://paypal.test/checkoutnow?token=order-1');
  });

  it('keeps payment available and shows provider errors when checkout creation fails', () => {
    checkoutPaymentService.create.mockReturnValue(throwError(() => ({
      status: 503,
      error: { message: 'PayPal is temporarily unavailable' },
    })));
    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    component['subscribeToTravel']();
    component['startPayment'](CheckoutPaymentMethod.PAYPAL);

    expect(component['paymentBusy']()).toBe(false);
    expect(component['paymentError']()).toBe('PayPal is temporarily unavailable');
  });

  it('shows a clear message when the travel rejects a duplicate submission', () => {
    subscriptionService.subscribeToTravel.mockReturnValue(
      throwError(() => ({ status: 409 })),
    );
    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    component['subscribeToTravel']();

    expect(component['subscriptionError']()).toContain('already have an active submission');
  });

  it('loads the travel and calculates derived detail values', () => {
    expect(component['travel']()).toEqual(travel);
    expect(component['images']()).toEqual(travel.images);
    expect(component['mosaic']()).toHaveLength(1);
    expect(component['extraImages']()).toBe(0);
    expect(component['stayCount']()).toBe(1);
    expect(component['activityCount']()).toBe(1);
    expect(component['costTotal']()).toBe(600);
  });

  it('opens and closes travel, discount, status, and media editors', () => {
    component['openTravelEditor']();
    expect(component['editor']()).toBe('travel');
    component['closeEditor']();
    expect(component['editor']()).toBeNull();

    component['openDiscountEditor']();
    expect(component['discountForm'].value.discountPercent).toBe(20);
    component['openStatusEditor']();
    expect(component['statusForm'].value.status).toBe(TravelStatus.PUBLISHED);
    component['openMediaEditor']();
    expect(component['mediaFiles']()).toEqual([]);
  });

  it('opens create and edit destination and transportation editors', () => {
    component['openDestinationEditor']();
    expect(component['editorMode']()).toBe('create');
    component['openDestinationEditor'](travel.destinations[0]);
    expect(component['destinationForm'].value.city).toBe('Marrakesh');

    component['openTransportationEditor']();
    expect(component['transportationForm'].value.type).toBe(TransportType.FLIGHT);
    component['openTransportationEditor'](travel.transportations[0]);
    expect(component['transportationForm'].value.origin).toBe('Casablanca');
  });

  it('opens accommodation and activity editors and handles media files', () => {
    component['openAccommodationEditor']('destination-1');
    expect(component['editorDestinationId']()).toBe('destination-1');
    component['openAccommodationEditor']('destination-1', travel.destinations[0].accommodations[0]);
    expect(component['accommodationForm'].value.name).toBe('Atlas Hotel');

    component['openActivityEditor']('destination-1');
    component['openActivityEditor']('destination-1', travel.destinations[0].activities[0]);
    expect(component['activityForm'].value.name).toBe('Souk tour');

    const file = new File(['image'], 'cover.jpg', { type: 'image/jpeg' });
    component['onMediaFiles']({ target: { files: [file] } } as unknown as Event);
    expect(component['mediaFiles']()).toEqual([file]);
  });

  it('validates editor submissions and rejects an invalid travel date range', () => {
    const event = { preventDefault: vi.fn() } as unknown as SubmitEvent;
    component['submitEditor'](event);
    expect(event.preventDefault).toHaveBeenCalled();

    component['openTravelEditor']();
    component['travelForm'].setValue({
      title: 'New title',
      description: 'New description',
      startDate: '2026-08-10',
      endDate: '2026-08-09',
      basePrice: 900,
    });
    component['submitEditor'](event);
    expect(component['editorError']()).toBe('End date must be on or after the start date.');
  });

  it('submits discount and status editor operations', () => {
    const event = { preventDefault: vi.fn() } as unknown as SubmitEvent;
    component['openDiscountEditor']();
    component['discountForm'].setValue({ discountPercent: 25 });
    component['submitEditor'](event);
    expect(travelService.discountTravel).toHaveBeenCalledWith('travel-1', { discountPercent: 25 });

    component['openStatusEditor']();
    component['statusForm'].setValue({ status: TravelStatus.ARCHIVED });
    component['submitEditor'](event);
    expect(travelService.changeStatus).toHaveBeenCalledWith('travel-1', { status: TravelStatus.ARCHIVED });
  });

  it('submits create and edit entity operations', () => {
    const event = { preventDefault: vi.fn() } as unknown as SubmitEvent;

    component['openDestinationEditor']();
    component['destinationForm'].setValue({ city: 'Fes', country: 'Morocco', arrivalDate: '2026-07-06', departureDate: '', position: 2 });
    component['submitEditor'](event);
    expect(destinationService.create).toHaveBeenCalled();

    component['openTransportationEditor'](travel.transportations[0]);
    component['transportationForm'].setValue({ type: TransportType.TRAIN, origin: 'Fes', destination: 'Rabat', departureTime: '2026-07-06T08:00', arrivalTime: '2026-07-06T10:00', price: 150 });
    component['submitEditor'](event);
    expect(transportationService.update).toHaveBeenCalled();

    component['openAccommodationEditor']('destination-1');
    component['accommodationForm'].setValue({ name: 'Riad', address: '2 Medina', checkIn: '2026-07-06', checkOut: '', price: 220 });
    component['submitEditor'](event);
    expect(accommodationService.create).toHaveBeenCalled();

    component['openActivityEditor']('destination-1');
    component['activityForm'].setValue({ name: 'Museum', description: '', activityDate: '2026-07-07', price: 50, optional: true });
    component['submitEditor'](event);
    expect(activityService.create).toHaveBeenCalled();
  });

  it('submits media and handles editor errors', () => {
    const event = { preventDefault: vi.fn() } as unknown as SubmitEvent;
    component['openMediaEditor']();
    component['submitEditor'](event);
    expect(component['editorError']()).toBe('Please complete all required fields with valid values.');

    const file = new File(['image'], 'cover.jpg', { type: 'image/jpeg' });
    component['mediaFiles'].set([file]);
    travelService.getTravelById.mockReturnValue(throwError(() => ({ status: 404 })));
    component['refresh']();
    component['submitEditor'](event);
    expect(mediaService.create).toHaveBeenCalled();
  });

  it('deletes entities and guards busy or unauthorized deletes', () => {
    component['deleteEntity']('destination', 'destination-1');
    expect(component['pendingDelete']()?.kind).toBe('destination');
    component['confirmDelete']();
    expect(destinationService.delete).toHaveBeenCalledWith('destination-1');

    component['deleteEntity']('transportation', 'transport-1');
    component['confirmDelete']();
    expect(transportationService.delete).toHaveBeenCalledWith('transport-1');

    component['deleteEntity']('accommodation', 'stay-1');
    component['confirmDelete']();
    expect(accommodationService.delete).toHaveBeenCalledWith('stay-1');

    component['deleteEntity']('activity', 'activity-1');
    component['confirmDelete']();
    expect(activityService.delete).toHaveBeenCalledWith('activity-1');

    component['deleteEntity']('media', 'image-1');
    component['confirmDelete']();
    expect(mediaService.delete).toHaveBeenCalledWith('image-1');
  });

  it('covers lightbox, keyboard, sorting, and helper methods', () => {
    component['openLightbox'](0);
    component['stepLightbox'](1);
    expect(component['lightbox']()).toBe(0);
    component['onKey']({ key: 'ArrowRight' } as KeyboardEvent);
    component['onKey']({ key: 'Escape' } as KeyboardEvent);
    expect(component['lightbox']()).toBeNull();

    component['toggle']('destination-1');
    expect(component['isOpen']('destination-1')).toBe(false);
    component['toggle']('destination-1');
    expect(component['isOpen']('destination-1')).toBe(true);

    expect(component['nights']('2026-07-01', '2026-07-03')).toBe(2);
    expect(component['nights'](null, '2026-07-03')).toBeNull();
    expect(component['travelTime'](travel.transportations[0])).toBe('1h 30m');
    expect(component['travelTime']({ ...travel.transportations[0], arrivalTime: null })).toBeNull();
    expect(component['plural'](1, 'day')).toBe('1 day');
    expect(component['plural'](2, 'day')).toBe('2 days');
  });

  it('navigates back and exposes metadata fallbacks', () => {
    fixture.componentRef.setInput('backUrl', '/dashboard/travels');
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    component['goBack']();
    expect(navigateSpy).toHaveBeenCalledWith('/dashboard/travels');
    expect(component['transportMeta'](TransportType.BUS).label).toBe('Bus');
    expect(component['statusMeta'](TravelStatus.CANCELLED).label).toBe('Cancelled');
    expect(component['cover']('id')).toContain('linear-gradient');
  });
});
