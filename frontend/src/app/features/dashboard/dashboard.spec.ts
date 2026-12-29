import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { Dashboard } from './dashboard';
import { AuthService } from '../../core/services/auth.service';
import { of, throwError } from 'rxjs';

describe('Dashboard', () => {
  let component: Dashboard;
  let fixture: ComponentFixture<Dashboard>;
  const authService = { getMe: vi.fn(() => of({ role: 'ADMIN' })) };

  beforeEach(async () => {
    authService.getMe.mockReset().mockReturnValue(of({ role: 'ADMIN' }));
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: AuthService, useValue: authService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('hides admin tabs from travel managers while keeping travel management visible', async () => {
    authService.getMe.mockReturnValueOnce(of({ role: 'TRAVEL_MANAGER' }));
    fixture.destroy();
    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    await fixture.whenStable();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('My travels');
    expect(text).toContain('Feedback');
    expect(text).not.toContain('Users');
    expect(text).not.toContain('Role requests');
    expect(text).not.toContain('Payments');
  });

  it('defaults to manager-safe tabs when loading the current user fails', async () => {
    authService.getMe.mockReturnValueOnce(throwError(() => new Error('offline')));
    fixture.destroy();
    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    await fixture.whenStable();

    expect(component.isAdmin()).toBe(false);
  });

  it('includes a Feedback tab linking to the admin feedback page', () => {
    fixture.detectChanges();
    const links = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLAnchorElement>('a'),
    );
    const feedbackLink = links.find((link) => (link.textContent ?? '').includes('Feedback'));
    expect(feedbackLink).toBeTruthy();
    expect(feedbackLink?.getAttribute('href')).toContain('feedback');
  });

  it('shows the Travels tab for administrators', () => {
    component.isAdmin.set(true);
    component.isManager.set(false);
    fixture.detectChanges();
    const links = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll<HTMLAnchorElement>('a'));
    const travelsLink = links.find((link) => (link.textContent ?? '').includes('Travels'));
    expect(travelsLink).toBeTruthy();
  });
});
