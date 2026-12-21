import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AuthService } from '../../core/services/auth.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelSubscription } from '../../shared/models/subscription';
import { Profile } from './profile';

describe('Profile', () => {
  let fixture: ComponentFixture<Profile>;
  const authService = { getMe: vi.fn() };
  const subscriptionService = { listMine: vi.fn(), cancel: vi.fn() };
  const pending: TravelSubscription = {
    id: 'submission-current',
    travelId: 'travel-current',
    travelTitle: 'Atlas Escape',
    travelerId: 'traveler-1',
    status: 'PENDING_PAYMENT',
    amount: 800,
    currency: 'MAD',
    expiresAt: '2026-07-01T12:15:00Z',
    createdAt: '2026-06-01T12:00:00Z',
    confirmedAt: null,
    cancelledAt: null,
  };
  const history: TravelSubscription = {
    ...pending,
    id: 'submission-old',
    travelId: 'travel-old',
    travelTitle: 'City Weekend',
    status: 'EXPIRED',
    expiresAt: null,
    createdAt: '2026-05-01T12:00:00Z',
  };

  beforeEach(async () => {
    authService.getMe.mockReset().mockReturnValue(of({
      id: 'traveler-1',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVEL_MANAGER',
      lastName: 'Traveler',
      phone: '555-0100',
      enabled: true,
    }));
    subscriptionService.listMine.mockReset().mockReturnValue(of([history, pending]));
    subscriptionService.cancel.mockReset().mockReturnValue(of({
      ...pending,
      status: 'CANCELLED',
      cancelledAt: '2026-06-15T12:00:00Z',
    }));

    await TestBed.configureTestingModule({
      imports: [Profile],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authService },
        { provide: SubscriptionService, useValue: subscriptionService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Profile);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('shows user details, the traveler-manager role, current submission and history', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Taylor Traveler');
    expect(text).toContain('Traveler manager');
    expect(text).toContain('taylor@example.com');
    expect(text).toContain('Atlas Escape');
    expect(text).toContain('City Weekend');
    expect(fixture.componentInstance.currentSubmission()?.id).toBe(pending.id);
  });

  it('cancels the current submission and updates it in the history list', () => {
    const cancelButton = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.cancel-button');
    expect(cancelButton).toBeTruthy();
    cancelButton?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm-button')?.click();
    fixture.detectChanges();

    expect(subscriptionService.cancel).toHaveBeenCalledWith(pending.id);
    expect(fixture.componentInstance.currentSubmission()).toBeNull();
    expect(fixture.componentInstance.subscriptions().find((item) => item.id === pending.id)?.status)
      .toBe('CANCELLED');
  });

  it('surfaces profile and submission load failures without crashing', () => {
    authService.getMe.mockReturnValue(throwError(() => new Error('profile unavailable')));
    subscriptionService.listMine.mockReturnValue(throwError(() => new Error('service unavailable')));

    const errorFixture = TestBed.createComponent(Profile);
    errorFixture.detectChanges();

    const text = (errorFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('We could not load your profile');
    expect(text).toContain('We could not load your travel submissions');
    expect(errorFixture.componentInstance.displayName()).toBe('');
    expect(errorFixture.componentInstance.roleLabel()).toBe('User');
  });

  it('shows cancellation failures and formats all submission statuses', () => {
    subscriptionService.cancel.mockReturnValue(throwError(() => new Error('cancel unavailable')));
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.cancel-button')?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm-button')?.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.cancelError()).toContain('We could not cancel this submission');
    expect(fixture.componentInstance.cancellingId()).toBeNull();
    expect(fixture.componentInstance.statusLabel('PENDING_PAYMENT')).toBe('Awaiting payment');
    expect(fixture.componentInstance.statusLabel('CONFIRMED')).toBe('Confirmed');
    expect(fixture.componentInstance.statusLabel('CANCELLED')).toBe('Cancelled');
    expect(fixture.componentInstance.statusLabel('EXPIRED')).toBe('Expired');
  });

  it('does not cancel a submission when the confirmation is dismissed', () => {
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.cancel-button')?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm-actions .cancel-button')?.click();

    expect(subscriptionService.cancel).not.toHaveBeenCalled();
    expect(fixture.componentInstance.currentSubmission()?.id).toBe(pending.id);
  });

  it('shows an empty state and traveler role when the user has no submissions', () => {
    authService.getMe.mockReturnValue(of({
      id: 'traveler-1',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVELER',
      lastName: null,
      phone: null,
      enabled: true,
    }));
    subscriptionService.listMine.mockReturnValue(of([]));

    const emptyFixture = TestBed.createComponent(Profile);
    emptyFixture.detectChanges();
    const text = (emptyFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Traveler');
    expect(text).toContain('No current submission');
    expect(text).toContain('Your travel submissions will appear here.');
  });
});
