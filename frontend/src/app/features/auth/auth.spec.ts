import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { Auth } from './auth';

describe('Auth', () => {
  let component: Auth;
  let fixture: ComponentFixture<Auth>;
  const authService = {
    login: vi.fn(),
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Auth],
      providers: [provideRouter([]), { provide: AuthService, useValue: authService }],
    }).compileComponents();

    authService.login.mockReset();
    fixture = TestBed.createComponent(Auth);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('renders the login fields and sign-in button', () => {
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('#username')).toBeTruthy();
    expect(element.querySelector('#password')).toBeTruthy();
    expect(element.querySelector('button[type="submit"]')?.textContent).toContain('Sign in');
  });

  it('does not send invalid credentials and marks the form as touched', () => {
    component.submit();

    expect(authService.login).not.toHaveBeenCalled();
    expect(component.loginForm.controls.username.touched).toBe(true);
    expect(component.loginForm.controls.password.touched).toBe(true);
  });

  it('logs in with valid credentials and navigates to home', () => {
    authService.login.mockReturnValue(of({ token: 'test-token' }));
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    component.loginForm.setValue({ username: 'traveler@example.com', password: 'password123' });

    component.submit();

    expect(authService.login).toHaveBeenCalledWith({
      username: 'traveler@example.com',
      password: 'password123',
    });
    expect(navigateSpy).toHaveBeenCalledWith('/home');
    expect(component.isSubmitting()).toBe(false);
  });

  it('allows another attempt after login fails', () => {
    authService.login.mockReturnValue(throwError(() => new Error('Login failed')));
    component.loginForm.setValue({ username: 'traveler@example.com', password: 'password123' });

    component.submit();

    expect(component.isSubmitting()).toBe(false);
  });
});
