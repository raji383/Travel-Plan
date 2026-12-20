import { Component, inject, signal } from '@angular/core';
import { AdminService, RoleChangeRequest } from '../../core/services/admin.service';
import { AuthService } from '../../core/services/auth.service';

@Component({
  imports: [],
  selector: 'app-home',
  styleUrl: './home.css',
  templateUrl: './home.html',
})
export class Home {
  private readonly admin = inject(AdminService);
  private readonly auth = inject(AuthService);
  readonly isTraveler = signal(false);
  readonly request = signal<RoleChangeRequest | null>(null);
  readonly loading = signal(true);
  readonly message = signal('');

  constructor() {
    this.auth.getMe().subscribe({ next: user => this.isTraveler.set(user.role === 'TRAVELER') });
    this.admin.getMyRoleChangeRequest().subscribe({
      next: request => { this.request.set(request); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }

  submitRequest(): void {
    this.message.set('');
    this.admin.requestTravelManagerRole().subscribe({
      next: request => { this.request.set(request); this.message.set('Your request was sent to the admin.'); },
      error: error => this.message.set(error?.error?.message ?? 'Could not submit your request.'),
    });
  }
}
