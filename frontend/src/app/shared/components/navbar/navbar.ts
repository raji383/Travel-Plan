import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { jwtDecode } from 'jwt-decode';
import { AuthService } from '../../../core/services/auth.service';

interface TokenPayload {
  email?: string;
  role?: string[];
}

@Component({
  imports: [RouterLink],
  selector: 'app-navbar',
  styleUrl: './navbar.css',
  templateUrl: './navbar.html',
})
export class Navbar {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly menuOpen = signal(false);
  readonly accountName = signal(this.getAccountName());

  toggleMenu(): void {
    this.menuOpen.update((open) => !open);
  }

  closeMenu(): void {
    this.menuOpen.set(false);
  }

  logout(): void {
    this.authService.logout();
    this.menuOpen.set(false);
    void this.router.navigateByUrl('/login');
  }

  private getAccountName(): string {
    const token = this.authService.getToken();
    if (!token) {
      return 'Account';
    }

    try {
      const payload = jwtDecode<TokenPayload>(token);
      if (payload.email) {
        return payload.email.split('@')[0];
      }
    } catch {
      return 'Account';
    }

    return 'Account';
  }
}
