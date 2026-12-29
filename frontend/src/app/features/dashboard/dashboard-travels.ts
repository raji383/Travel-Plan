import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AuthService } from '../../core/services/auth.service';
import { MyTravels } from '../my-travels/my-travels';
import { Travels } from '../../shared/components/travels/travels';

type TravelView = 'all' | 'mine';

@Component({
  selector: 'app-dashboard-travels',
  imports: [MyTravels, Travels],
  templateUrl: './dashboard-travels.html',
  styleUrl: './dashboard-travels.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardTravels {
  private readonly authService = inject(AuthService);
  protected readonly role = signal('');
  protected readonly view = signal<TravelView>('all');
  protected readonly loading = signal(true);
  protected readonly error = signal(false);
  protected readonly isAdmin = computed(() => this.role() === 'ADMIN');
  protected readonly isManager = computed(() => this.role() === 'TRAVEL_MANAGER');

  constructor() { this.loadRole(); }

  protected loadRole(): void {
    this.loading.set(true);
    this.error.set(false);
    this.authService.getMe().subscribe({
      next: (user) => {
        this.role.set(user.role);
        this.view.set(user.role === 'TRAVEL_MANAGER' ? 'mine' : 'all');
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }
}
