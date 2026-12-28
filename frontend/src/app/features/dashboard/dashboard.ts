import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  selector: 'app-dashboard',
  styleUrl: './dashboard.css',
  templateUrl: './dashboard.html',
})
export class Dashboard {
  private readonly authService = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly isAdmin = signal(false);
  readonly isManager = signal(false);

  constructor() {
    this.authService.getMe().subscribe({
      next: (user) => {
        this.isAdmin.set(user.role === 'ADMIN');
        this.isManager.set(user.role === 'TRAVEL_MANAGER');
        if (
          this.route.snapshot.routeConfig?.path === 'dashboard' &&
          !this.route.snapshot.firstChild
        ) {
          void this.router.navigate([
            user.role === 'TRAVEL_MANAGER'
              ? '/dashboard/manager-stats'
              : user.role === 'ADMIN'
                ? '/dashboard/admin-stats'
                : '/dashboard/travels',
          ]);
        }
      },
      error: () => {
        this.isAdmin.set(false);
        this.isManager.set(false);
      },
    });
  }
}
