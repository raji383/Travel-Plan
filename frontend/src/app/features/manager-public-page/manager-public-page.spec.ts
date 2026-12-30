import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { of, throwError } from 'rxjs';

import { ManagerService } from '../../core/services/manager.service';
import { ManagerPublicPage } from './manager-public-page';

describe('ManagerPublicPage', () => {
  let fixture: ComponentFixture<ManagerPublicPage>;
  let component: ManagerPublicPage;
  const manager = { getProfile: vi.fn(), getStats: vi.fn(), getRatings: vi.fn() };

  beforeEach(async () => {
    manager.getProfile.mockReset().mockReturnValue(of({ id: 'manager-1', firstName: 'Alice', lastName: 'Smith' }));
    manager.getStats.mockReset().mockReturnValue(of({ publishedTravels: 3, completedTravels: 2, travelersServed: 8, organizedTravels: 4, cancelledTravels: 1 }));
    manager.getRatings.mockReset().mockReturnValue(of({ average: 4.5, count: 2, ratings: [{ rating: 5, comment: 'Excellent', travelTitle: 'Atlas', date: '2026-01-01' }], page: 0, size: 10, totalPages: 2 }));

    await TestBed.configureTestingModule({
      imports: [ManagerPublicPage],
      providers: [{ provide: ManagerService, useValue: manager }],
    }).compileComponents();

    fixture = TestBed.createComponent(ManagerPublicPage);
    fixture.componentRef.setInput('id', 'manager-1');
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads profile, stats and ratings', () => {
    expect(component['state']()).toBe('ready');
    expect(component['profile']()?.firstName).toBe('Alice');
    expect(component['stats']()?.completedTravels).toBe(2);
    expect(component['ratings']()?.ratings).toHaveLength(1);
    expect(component['fullName']()).toBe('Alice Smith');
    expect(component['initials']()).toBe('AS');

    component['loadMore']();
    expect(manager.getRatings).toHaveBeenCalledWith('manager-1', 1);
  });

  it('handles profile not found and general load failures', () => {
    manager.getProfile.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));
    const notFoundFixture = TestBed.createComponent(ManagerPublicPage);
    notFoundFixture.componentRef.setInput('id', 'missing');
    notFoundFixture.detectChanges();
    expect(notFoundFixture.componentInstance['state']()).toBe('notfound');

    manager.getProfile.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 500 })));
    const failedFixture = TestBed.createComponent(ManagerPublicPage);
    failedFixture.componentRef.setInput('id', 'broken');
    failedFixture.detectChanges();
    expect(failedFixture.componentInstance['state']()).toBe('failed');
  });

  it('handles stats and ratings failures', () => {
    manager.getStats.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 500 })));
    const statsFixture = TestBed.createComponent(ManagerPublicPage);
    statsFixture.componentRef.setInput('id', 'manager-1');
    statsFixture.detectChanges();
    expect(statsFixture.componentInstance['state']()).toBe('failed');

    manager.getStats.mockReturnValue(of({ publishedTravels: 1, completedTravels: 1, travelersServed: 2, organizedTravels: 1, cancelledTravels: 0 }));
    manager.getRatings.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 500 })));
    const ratingsFixture = TestBed.createComponent(ManagerPublicPage);
    ratingsFixture.componentRef.setInput('id', 'manager-1');
    ratingsFixture.detectChanges();
    expect(ratingsFixture.componentInstance['state']()).toBe('failed');
  });

  it('handles append pagination and empty profile formatting', () => {
    component['ratings']?.set({ average: 4, count: 2, ratings: [{ rating: 4, comment: null, travelTitle: 'Old', date: '2025-01-01' }], page: 0, size: 10, totalPages: 3 });
    component['loadMore']();
    expect(manager.getRatings).toHaveBeenCalledWith('manager-1', 1);
    component['profile'].set(null);
    expect(component['fullName']()).toBe('');
    expect(component['initials']()).toBe('');
  });
});
