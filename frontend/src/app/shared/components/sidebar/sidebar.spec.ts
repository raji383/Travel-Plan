import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { User } from '../../models/auth';
import { Sidebar } from './sidebar';

describe('Sidebar', () => {
  let component: Sidebar;
  let fixture: ComponentFixture<Sidebar>;
  const authService = {
    getMe: vi.fn<() => Observable<User | null>>(() => of(null)),
  };

  beforeEach(async () => {
    authService.getMe.mockClear();
    await TestBed.configureTestingModule({
      imports: [Sidebar],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Sidebar);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('toggles the collapsed state', () => {
    expect(component.collapsed()).toBe(false);

    component.toggleSidebar();

    expect(component.collapsed()).toBe(true);
  });

  it('shows the shared dashboard link to admins', async () => {
    authService.getMe.mockReturnValue(of({
      id: 'admin-1',
      username: 'Admin',
      email: 'admin@example.com',
      role: 'ADMIN',
      lastName: null,
      phone: null,
      enabled: true,
    }));
    const adminFixture = TestBed.createComponent(Sidebar);
    adminFixture.detectChanges();
    await adminFixture.whenStable();

    const links = Array.from(
      (adminFixture.nativeElement as HTMLElement).querySelectorAll<HTMLAnchorElement>('a'),
    ).map((link) => link.getAttribute('href'));
    expect(links).toContain('/dashboard');
  });

  it('shows the shared dashboard link to travel managers', async () => {
    authService.getMe.mockReturnValue(of({
      id: 'manager-1',
      username: 'Manager',
      email: 'manager@example.com',
      role: 'TRAVEL_MANAGER',
      lastName: null,
      phone: null,
      enabled: true,
    }));
    const managerFixture = TestBed.createComponent(Sidebar);
    managerFixture.detectChanges();
    await managerFixture.whenStable();

    const links = Array.from(
      (managerFixture.nativeElement as HTMLElement).querySelectorAll<HTMLAnchorElement>('a'),
    ).map((link) => link.getAttribute('href'));
    expect(links).toContain('/dashboard');
  });

  it.each(['TRAVELER', 'TRAVEL_MANAGER', 'ADMIN'] as const)(
    'shows My stats to %s users', async (role) => {
      authService.getMe.mockReturnValue(of({
        id: 'user-1', username: 'User', email: 'user@example.com', role,
        lastName: null, phone: null, enabled: true,
      }));
      const roleFixture = TestBed.createComponent(Sidebar);
      roleFixture.detectChanges();
      await roleFixture.whenStable();

      const links = Array.from(
        (roleFixture.nativeElement as HTMLElement).querySelectorAll<HTMLAnchorElement>('a'),
      ).map((link) => link.getAttribute('href'));
      expect(links).toContain('/my-stats');
    },
  );
});
