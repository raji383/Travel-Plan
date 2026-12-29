import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { AdminService } from '../../core/services/admin.service';
import { RoleRequests } from './role-requests';

describe('RoleRequests', () => {
  let fixture: ComponentFixture<RoleRequests>;
  let component: RoleRequests;
  const admin = { getRoleChangeRequests: vi.fn(), reviewRoleChangeRequest: vi.fn() };

  beforeEach(async () => {
    admin.getRoleChangeRequests.mockReset().mockReturnValue(of([
      { id: 'request-1', travelerId: 'traveler-1', travelerExists: true, firstName: 'Sam', lastName: 'Doe', email: 'sam@example.com', status: 'PENDING', createdAt: '2026-01-01T00:00:00Z' },
    ]));
    admin.reviewRoleChangeRequest.mockReset().mockReturnValue(of(undefined));

    await TestBed.configureTestingModule({
      imports: [RoleRequests],
      providers: [{ provide: AdminService, useValue: admin }],
    }).compileComponents();

    fixture = TestBed.createComponent(RoleRequests);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads and approves a pending role request', () => {
    expect(component.requests()).toHaveLength(1);
    component.review(component.requests()[0], true);
    expect(admin.reviewRoleChangeRequest).toHaveBeenCalledWith('request-1', true);
    expect(component.message()).toBe('Request approved.');
  });

  it('reports review and loading failures', () => {
    admin.reviewRoleChangeRequest.mockReturnValue(throwError(() => new Error('failed')));
    component.review(component.requests()[0], false);
    expect(component.message()).toBe('Could not update this request.');

    admin.getRoleChangeRequests.mockReset().mockReturnValue(throwError(() => new Error('failed')));
    component.load();
    expect(component.loading()).toBe(false);
    expect(component.message()).toBe('Could not load role requests.');
  });

  it('renders the deleted-travel and rejected states', () => {
    admin.getRoleChangeRequests.mockReset().mockReturnValue(of([
      { id: 'request-2', travelerId: 'deleted-1', travelerExists: false, firstName: null, lastName: null, email: null, status: 'PENDING', createdAt: '2026-01-02T00:00:00Z' },
    ]));
    const deletedFixture = TestBed.createComponent(RoleRequests);
    deletedFixture.detectChanges();
    const deleted = deletedFixture.componentInstance.requests()[0];
    deletedFixture.componentInstance.review(deleted, false);
    expect(deletedFixture.componentInstance.message()).toBe('Deleted traveler request closed.');
  });
});
