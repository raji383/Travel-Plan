import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { Sidebar } from './sidebar';

describe('Sidebar', () => {
  let component: Sidebar;
  let fixture: ComponentFixture<Sidebar>;
  const authService = {
    getMe: vi.fn(() => of(null)),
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

  it('shows the dashboard link to travel managers', () => {
    component.user.set({
      id: 'manager-1', username: 'manager', email: 'manager@example.com',
      role: 'TRAVEL_MANAGER', lastName: null, phone: null, enabled: true,
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Dashboard');
  });
});
