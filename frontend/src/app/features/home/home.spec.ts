import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AdminService } from '../../core/services/admin.service';
import { AuthService } from '../../core/services/auth.service';
import { Home } from './home';

describe('Home', () => {
  let component: Home;
  let fixture: ComponentFixture<Home>;
  const adminService = {
    getMyRoleChangeRequest: vi.fn(),
    requestTravelManagerRole: vi.fn(),
  };
  const authService = {
    getMe: vi.fn(),
  };

  beforeEach(async () => {
    adminService.getMyRoleChangeRequest.mockReturnValue(of(null));
    adminService.requestTravelManagerRole.mockReturnValue(of({
      id: 'request-id',
      travelerId: 'traveler-id',
      firstName: 'Ada',
      lastName: 'Lovelace',
      email: 'ada@example.com',
      status: 'PENDING',
      createdAt: new Date().toISOString(),
      reviewedAt: null,
    }));
    authService.getMe.mockReturnValue(of({
      id: 'traveler-id',
      username: 'Ada',
      email: 'ada@example.com',
      role: 'TRAVELER',
      lastName: 'Lovelace',
      phone: '',
      enabled: true,
    }));
    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [
        { provide: AdminService, useValue: adminService },
        { provide: AuthService, useValue: authService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Home);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('submits a travel manager request and displays its status', () => {
    component.submitRequest();
    fixture.detectChanges();

    expect(adminService.requestTravelManagerRole).toHaveBeenCalledOnce();
    expect(component.request()?.status).toBe('PENDING');
    expect(fixture.nativeElement.textContent).toContain('Your request was sent to the admin.');
  });
});
