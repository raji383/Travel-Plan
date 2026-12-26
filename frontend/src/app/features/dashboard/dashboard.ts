import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  selector: 'app-dashboard',
  styleUrl: './dashboard.css',
  templateUrl: './dashboard.html',
})
export class Dashboard {
  private readonly authService = inject(AuthService);
  readonly isAdmin = signal(false);

  constructor() {
    this.authService.getMe().subscribe({
      next: (user) => this.isAdmin.set(user.role === 'ADMIN'),
      error: () => this.isAdmin.set(false),
    });
  }
}
