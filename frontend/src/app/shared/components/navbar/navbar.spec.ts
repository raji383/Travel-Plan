import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { Navbar } from './navbar';

describe('Navbar', () => {
  let component: Navbar;
  let fixture: ComponentFixture<Navbar>;
  const authService = {
    getToken: vi.fn(),
    logout: vi.fn(),
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Navbar],
      providers: [provideRouter([]), { provide: AuthService, useValue: authService }],
    }).compileComponents();

    authService.getToken.mockReset().mockReturnValue(null);
    authService.logout.mockReset();
    fixture = TestBed.createComponent(Navbar);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  afterEach(() => vi.restoreAllMocks());

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('toggles and closes the account menu', () => {
    component.toggleMenu();
    expect(component.menuOpen()).toBe(true);

    component.closeMenu();
    expect(component.menuOpen()).toBe(false);
  });

  it('provides a profile link in the account menu', () => {
    component.toggleMenu();
    fixture.detectChanges();

    const profileLink = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLAnchorElement>('.account-menu a[routerLink="/profile"]');
    expect(profileLink?.textContent).toContain('My profile');
  });

  it('logs out and navigates to login', () => {
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    component.logout();

    expect(authService.logout).toHaveBeenCalled();
    expect(navigateSpy).toHaveBeenCalledWith('/login');
    expect(component.menuOpen()).toBe(false);
  });
});
