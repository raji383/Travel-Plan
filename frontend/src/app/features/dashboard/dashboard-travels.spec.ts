import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AuthService } from '../../core/services/auth.service';
import { ManagerPayoutService } from '../../core/services/manager-payout.service';
import { ManagerService } from '../../core/services/manager.service';
import { TravelService } from '../../core/services/travel-service';
import { DashboardTravels } from './dashboard-travels';

describe('DashboardTravels', () => {
  let fixture: ComponentFixture<DashboardTravels>;
  const authService = { getMe: vi.fn() };
  const managerService = { getMyTravels: vi.fn() };
  const travelService = { search: vi.fn(), suggestions: vi.fn() };
  const payoutService = { updatePaypalEmail: vi.fn() };

  beforeEach(async () => {
    authService.getMe.mockReset().mockReturnValue(of({ role: 'ADMIN' }));
    managerService.getMyTravels.mockReset().mockReturnValue(of([]));
    travelService.search.mockReset().mockReturnValue(of({ content: [], totalElements: 0, totalPages: 0, page: 0, size: 9 }));
    travelService.suggestions.mockReset().mockReturnValue(of([]));
    payoutService.updatePaypalEmail.mockReset().mockReturnValue(of({}));
    await TestBed.configureTestingModule({
      imports: [DashboardTravels],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authService },
        { provide: ManagerService, useValue: managerService },
        { provide: TravelService, useValue: travelService },
        { provide: ManagerPayoutService, useValue: payoutService },
      ],
    }).compileComponents();
  });

  it('lets an admin switch between all travels and only their own travels on the same page', async () => {
    fixture = TestBed.createComponent(DashboardTravels);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const buttons = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'));
    const mine = buttons.find((button) => button.textContent?.trim() === 'My travels')!;
    mine.click();
    fixture.detectChanges();

    expect(managerService.getMyTravels).toHaveBeenCalledOnce();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No travels created yet');
    expect((fixture.nativeElement as HTMLElement).querySelector('.travel-switch')).toBeTruthy();
  });

  it('shows only the owned-travels view to a travel manager', async () => {
    authService.getMe.mockReturnValueOnce(of({ role: 'TRAVEL_MANAGER' }));
    fixture = TestBed.createComponent(DashboardTravels);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(managerService.getMyTravels).toHaveBeenCalledOnce();
    expect(travelService.search).not.toHaveBeenCalled();
    expect((fixture.nativeElement as HTMLElement).querySelector('.travel-switch')).toBeNull();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('My travels');
  });
});
