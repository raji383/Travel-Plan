import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { ManagerService } from '../../core/services/manager.service';
import { TravelResponse, TravelStatus } from '../../shared/models/travel';
import { MyTravels } from './my-travels';

describe('MyTravels', () => {
  let fixture: ComponentFixture<MyTravels>;
  const managerService = { getMyTravels: vi.fn() };

  beforeEach(async () => {
    managerService.getMyTravels.mockReset().mockReturnValue(of([travel('own-1', 'My Morocco trip')]));
    await TestBed.configureTestingModule({
      imports: [MyTravels],
      providers: [provideRouter([]), { provide: ManagerService, useValue: managerService }],
    }).compileComponents();
    fixture = TestBed.createComponent(MyTravels);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('shows the signed-in account travel list and management links', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(managerService.getMyTravels).toHaveBeenCalledOnce();
    expect(text).toContain('My Morocco trip');
    expect(text).toContain('1 travel created by you');
    expect((fixture.nativeElement as HTMLElement).querySelector('a[href="/dashboard/travels/own-1"]')).toBeTruthy();
  });

  it('shows an empty state when the account has not created travels', async () => {
    managerService.getMyTravels.mockReturnValue(of([]));
    fixture.componentInstance['load']();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No travels created yet');
  });

  it('shows a retry action when owned travels fail to load', () => {
    managerService.getMyTravels.mockReturnValue(throwError(() => new Error('offline')));
    fixture.componentInstance['load']();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Travels created by your account');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Please try again');
  });
});

function travel(id: string, title: string): TravelResponse {
  return {
    id, title, description: '', startDate: '2026-07-01', endDate: '2026-07-05', durationInDays: 5,
    basePrice: 1000, discountPercent: 0, finalPrice: 1000, currency: 'MAD', status: TravelStatus.PUBLISHED,
    createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
  };
}
