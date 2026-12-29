import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ManagerService } from '../../core/services/manager.service';
import { TravelResponse } from '../../shared/models/travel';

@Component({
  selector: 'app-my-travels',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './my-travels.html',
  styleUrl: './my-travels.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyTravels {
  private readonly managerService = inject(ManagerService);
  protected readonly travels = signal<TravelResponse[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');

  constructor() { this.load(); }

  protected load(): void {
    this.loading.set(true);
    this.error.set('');
    this.managerService.getMyTravels().subscribe({
      next: (travels) => {
        this.travels.set([...travels].sort((a, b) => a.startDate.localeCompare(b.startDate)));
        this.loading.set(false);
      },
      error: () => {
        this.travels.set([]);
        this.error.set('We could not load travels created by your account. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected statusClass(status: string): string { return status.toLowerCase(); }
}
