import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { Register } from './register';

describe('Register', () => {
  let component: Register;
  let fixture: ComponentFixture<Register>;
  const authService = {
    register: vi.fn(),
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Register],
      providers: [provideRouter([]), { provide: AuthService, useValue: authService }],
    }).compileComponents();

    authService.register.mockReset();
    fixture = TestBed.createComponent(Register);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('marks invalid fields and does not submit', () => {
    component.submit();

    expect(component.registerForm.controls.firstName.touched).toBe(true);
    expect(authService.register).not.toHaveBeenCalled();
  });

  it('creates an account and offers a link to sign in', () => {
    authService.register.mockReturnValue(of({
      id: 'user-id',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVELER',
      lastName: 'Traveler',
      phone: '555-0100',
      enabled: true,
    }));
    component.registerForm.setValue({
      firstName: 'Taylor',
      lastName: 'Traveler',
      email: 'taylor@example.com',
      phone: '555-0100',
      password: 'password123',
      confirmPassword: 'password123',
    });

    component.submit();
    fixture.detectChanges();

    expect(authService.register).toHaveBeenCalledWith({
      username: 'Taylor',
      lastName: 'Traveler',
      email: 'taylor@example.com',
      phone: '555-0100',
      password: 'password123',
      confirmPassword: 'password123',
    });
    expect(component.isRegistered()).toBe(true);
    expect(fixture.nativeElement.querySelector('a[routerLink="/login"]')).toBeTruthy();
  });

  it('does not submit when passwords do not match', () => {
    component.registerForm.setValue({
      firstName: 'Taylor',
      lastName: 'Traveler',
      email: 'taylor@example.com',
      phone: '555-0100',
      password: 'password123',
      confirmPassword: 'differentpass',
    });

    component.submit();

    expect(component.registerForm.hasError('passwordsDoNotMatch')).toBe(true);
    expect(authService.register).not.toHaveBeenCalled();
  });

  it('shows an error and allows another attempt when registration fails', () => {
    authService.register.mockReturnValue(throwError(() => new Error('Registration failed')));
    component.registerForm.setValue({
      firstName: 'Taylor',
      lastName: 'Traveler',
      email: 'taylor@example.com',
      phone: '555-0100',
      password: 'password123',
      confirmPassword: 'password123',
    });

    component.submit();

    expect(component.isSubmitting()).toBe(false);
    expect(component.submitError()).toBe(
      'Unable to create your account. Please review your details and try again.',
    );
  });
});
