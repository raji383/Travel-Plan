import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of, switchMap } from 'rxjs';

import { AdminAnalyticsService } from '../../core/services/admin-analytics.service';
import { AdminService } from '../../core/services/admin.service';
import { FeedbackService } from '../../core/services/feedback.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { AdminEarningSummary, AdminPaymentOverview, AdminTransactionSummary } from '../../shared/models/admin-statistics';
import { User } from '../../shared/models/admin';
import { Feedback } from '../../shared/models/feedback';
import { TravelSubscription } from '../../shared/models/subscription';
import { TravelDetailResponse, TravelSummaryDto } from '../../shared/models/travel';

interface HistoryTravel {
  summary: TravelSummaryDto;
  detail: TravelDetailResponse;
  subscriptions: TravelSubscription[];
  transactions: AdminTransactionSummary[];
  earnings: AdminEarningSummary[];
  feedback: Feedback[];
  managerName: string;
}

@Component({
  selector: 'app-admin-travel-history',
  imports: [DatePipe, CurrencyPipe, RouterLink],
  templateUrl: './admin-travel-history.html',
  styleUrl: './admin-travel-history.css',
})
export class AdminTravelHistory {
  private readonly analyticsService = inject(AdminAnalyticsService);
  private readonly adminService = inject(AdminService);
  private readonly feedbackService = inject(FeedbackService);
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly travelService = inject(TravelService);

  protected readonly travels = signal<HistoryTravel[]>([]);
  protected readonly managers = signal<User[]>([]);
  protected readonly payments = signal<AdminPaymentOverview | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly statusFilter = signal('');
  protected readonly statusChips = [
    { value: '', label: 'All' },
    { value: 'PUBLISHED', label: 'Published' },
    { value: 'ARCHIVED', label: 'Archived' },
    { value: 'CANCELLED', label: 'Cancelled' },
  ];
  protected readonly managerFilter = signal('');
  protected readonly destinationFilter = signal('');
  protected readonly fromDate = signal('');
  protected readonly toDate = signal('');
  protected readonly minRevenue = signal<number | null>(null);
  protected readonly maxRevenue = signal<number | null>(null);
  protected readonly currency = signal('MAD');

  protected readonly destinations = computed(() => [...new Set(this.travels()
    .flatMap((item) => item.detail.destinations.map((destination) => `${destination.city}, ${destination.country}`)))].sort());
  protected readonly currencies = computed(() => {
    const values = new Set((this.payments()?.earnings ?? []).map((earning) => earning.currency));
    return values.size ? [...values].sort() : ['MAD'];
  });
  protected readonly filteredTravels = computed(() => this.travels().filter((item) => {
    if (this.statusFilter() && item.detail.status !== this.statusFilter()) return false;
    if (this.managerFilter() && item.detail.createdBy !== this.managerFilter()) return false;
    const destinations = item.detail.destinations.map((destination) => `${destination.city}, ${destination.country}`);
    if (this.destinationFilter() && !destinations.includes(this.destinationFilter())) return false;
    if (this.fromDate() && item.detail.endDate < this.fromDate()) return false;
    if (this.toDate() && item.detail.startDate > this.toDate()) return false;
    const revenue = this.revenue(item);
    if (this.minRevenue() !== null && revenue < this.minRevenue()!) return false;
    if (this.maxRevenue() !== null && revenue > this.maxRevenue()!) return false;
    return true;
  }));

  protected readonly totals = computed(() => {
    const items = this.filteredTravels();
    return {
      revenue: items.reduce((sum, item) => sum + this.revenue(item), 0),
      subscriptions: items.reduce((sum, item) => sum + item.subscriptions.length, 0),
      reviews: items.reduce((sum, item) => sum + item.feedback.length, 0),
    };
  });

  constructor() { this.load(); }

  protected load(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      managers: this.adminService.getAllUsers(),
      summaries: this.getAllTravels(),
      payments: this.analyticsService.getOverview(),
      feedback: this.feedbackService.getAdminFeedback(),
    }).pipe(switchMap(({ managers, summaries, payments, feedback }) => {
      const managerUsers = managers.filter((user) => user.role === 'TRAVEL_MANAGER');
      this.managers.set(managerUsers);
      this.payments.set(payments);
      const currency = payments.earnings[0]?.currency ?? payments.transactions[0]?.currency ?? 'MAD';
      this.currency.set(currency);
      if (!summaries.length) return of({ rows: [] as HistoryTravel[] });
      return forkJoin(summaries.map((summary) => forkJoin({
        summary: of(summary),
        detail: this.travelService.getTravelById(summary.id),
        subscriptions: this.subscriptionService.listForTravel(summary.id).pipe(catchError(() => of([] as TravelSubscription[]))),
      }))).pipe(map((loaded) => ({
        rows: loaded.map(({ summary, detail, subscriptions }) => ({
          summary,
          detail,
          subscriptions,
          transactions: payments.transactions.filter((item) => item.travelId === summary.id),
          earnings: payments.earnings.filter((item) => item.travelId === summary.id),
          feedback: feedback.filter((item) => item.travelId === summary.id),
          managerName: managerUsers.find((user) => String(user.id) === detail.createdBy)?.username
            ?? `Manager ${detail.createdBy.slice(0, 8)}`,
        })),
      })));
    })).subscribe({
      next: ({ rows }) => {
        this.travels.set(rows.sort((a, b) => b.detail.startDate.localeCompare(a.detail.startDate)));
        this.loading.set(false);
      },
      error: () => {
        this.error.set('We could not load travel history. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected revenue(item: HistoryTravel): number {
    return item.earnings
      .filter((earning) => earning.status !== 'REVERSED' && earning.currency === this.currency())
      .reduce((total, earning) => total + Number(earning.grossAmount), 0);
  }

  protected resetFilters(): void {
    this.statusFilter.set('');
    this.managerFilter.set('');
    this.destinationFilter.set('');
    this.fromDate.set('');
    this.toDate.set('');
    this.minRevenue.set(null);
    this.maxRevenue.set(null);
  }

  protected destinationsText(item: HistoryTravel): string {
    return item.detail.destinations.map((destination) => `${destination.city}, ${destination.country}`).join(' · ')
      || 'No destinations listed';
  }

  protected statusClass(status: string): string { return status.toLowerCase(); }

  private getAllTravels() {
    const pageSize = 100;
    return this.travelService.search({ page: 0, size: pageSize }).pipe(switchMap((first) => {
      if (first.totalPages <= 1) return of(first.content);
      const pages = Array.from({ length: first.totalPages - 1 }, (_, index) => index + 1);
      return forkJoin(pages.map((page) => this.travelService.search({ page, size: pageSize })))
        .pipe(map((remaining) => [...first.content, ...remaining.flatMap((page) => page.content)]));
    }));
  }
}
