import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of, switchMap } from 'rxjs';

import { AdminAnalyticsService } from '../../core/services/admin-analytics.service';
import { AdminService } from '../../core/services/admin.service';
import { FeedbackService } from '../../core/services/feedback.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { ManagerService } from '../../core/services/manager.service';
import { AdminEarningSummary, AdminPaymentOverview, AdminTransactionSummary } from '../../shared/models/admin-statistics';
import { User } from '../../shared/models/admin';
import { Feedback } from '../../shared/models/feedback';
import { TravelSubscription } from '../../shared/models/subscription';
import { AdminTravelRanking, TravelSummaryDto } from '../../shared/models/travel';
import { ManagerStats } from '../../shared/models/manager';

interface Amount { currency: string; amount: number; }
interface TravelData { travel: TravelSummaryDto; subscriptions: TravelSubscription[]; }
interface TrendMonth { label: string; platformRevenue: number; subscriptions: number; travels: number; }
interface ManagerPerformance {
  managerId: string;
  name: string;
  averageRating: number;
  reviewCount: number;
  income: Amount[];
  organizedTravels: number;
  completedTravels: number;
  cancelledTravels: number;
  travelersServed: number;
  score: number;
}

@Component({
  selector: 'app-admin-statistics',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './admin-statistics.html',
  styleUrl: './admin-statistics.css',
})
export class AdminStatistics {
  private readonly analyticsService = inject(AdminAnalyticsService);
  private readonly adminService = inject(AdminService);
  private readonly feedbackService = inject(FeedbackService);
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly travelService = inject(TravelService);
  private readonly managerService = inject(ManagerService);

  protected readonly users = signal<User[]>([]);
  protected readonly travels = signal<TravelData[]>([]);
  protected readonly travelRankings = signal<AdminTravelRanking[]>([]);
  protected readonly managerStats = signal<Record<string, ManagerStats>>({});
  protected readonly feedback = signal<Feedback[]>([]);
  protected readonly payments = signal<AdminPaymentOverview | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly selectedCurrency = signal('MAD');

  protected readonly currencies = computed(() => {
    const values = new Set<string>();
    for (const transaction of this.payments()?.transactions ?? []) values.add(transaction.currency);
    for (const earning of this.payments()?.earnings ?? []) values.add(earning.currency);
    return [...values].sort();
  });
  protected readonly travelers = computed(() => this.users().filter((user) => user.role === 'TRAVELER').length);
  protected readonly managers = computed(() => this.users().filter((user) => user.role === 'TRAVEL_MANAGER').length);
  protected readonly allSubscriptions = computed(() => this.travels().flatMap((item) => item.subscriptions));
  protected readonly confirmedSubscriptions = computed(() => this.allSubscriptions().filter((item) => item.status === 'CONFIRMED').length);
  protected readonly cancelledSubscriptions = computed(() => this.allSubscriptions().filter((item) => item.status === 'CANCELLED').length);
  protected readonly publishedTravels = computed(() => this.travels().filter((item) => item.travel.status === 'PUBLISHED').length);
  protected readonly cancelledTravels = computed(() => this.travels().filter((item) => item.travel.status === 'CANCELLED').length);
  // Earning rows represent captured payments. Excluding reversed rows avoids
  // counting refunded payments in gross volume, commission, or manager earnings.
  protected readonly grossPaymentVolume = computed(() => this.earningAmounts((earning) => earning.status !== 'REVERSED' ? earning.grossAmount : 0));
  protected readonly platformRevenue = computed(() => this.earningAmounts((earning) => earning.status !== 'REVERSED' ? earning.commission : 0));
  protected readonly totalRefunds = computed(() => this.transactionAmounts((transaction) => transaction.status === 'REFUNDED' ? transaction.amount : 0));
  protected readonly totalManagerEarnings = computed(() => this.earningAmounts((earning) => earning.status !== 'REVERSED' ? earning.netAmount : 0));
  protected readonly pendingPayouts = computed(() => this.earningAmounts((earning) => ['PENDING', 'PROCESSING'].includes(earning.status) ? earning.netAmount : 0));
  protected readonly averageRating = computed(() => this.feedback().length
    ? this.feedback().reduce((total, item) => total + item.rating, 0) / this.feedback().length
    : 0);
  protected readonly managerRanking = computed(() => {
    const users = new Map(this.users().map((user) => [String(user.id), user]));
    const incomeByManager = new Map<string, Amount[]>();
    const totals = new Map<string, Amount>();
    for (const earning of this.payments()?.earnings ?? []) {
      if (earning.status === 'REVERSED') continue;
      const key = `${earning.managerId}:${earning.currency}`;
      const total = totals.get(key) ?? { currency: earning.currency, amount: 0 };
      total.amount += Number(earning.netAmount);
      totals.set(key, total);
    }
    const grouped = new Map<string, Amount[]>();
    for (const [key, amount] of totals) {
      const managerId = key.slice(0, key.lastIndexOf(':'));
      const values = grouped.get(managerId) ?? [];
      values.push(amount);
      grouped.set(managerId, values);
    }
    for (const [managerId, amounts] of grouped) incomeByManager.set(managerId, amounts);

    const managerIds = this.users().filter((user) => user.role === 'TRAVEL_MANAGER').map((user) => String(user.id));
    const maxIncome = Math.max(0, ...managerIds.map((id) => incomeByManager.get(id)
      ?.find((item) => item.currency === this.selectedCurrency())?.amount ?? 0));
    const stats = this.managerStats();
    const maxCompleted = Math.max(0, ...managerIds.map((id) => stats[id]?.completedTravels ?? 0));
    const maxTravelers = Math.max(0, ...managerIds.map((id) => stats[id]?.travelersServed ?? 0));
    const feedbackByManager = new Map<string, Feedback[]>();
    const managerByTravel = new Map<string, string>();
    for (const earning of this.payments()?.earnings ?? []) managerByTravel.set(earning.travelId, earning.managerId);
    for (const item of this.feedback()) {
      const managerId = managerByTravel.get(item.travelId);
      if (!managerId) continue;
      const list = feedbackByManager.get(managerId) ?? [];
      list.push(item);
      feedbackByManager.set(managerId, list);
    }

    return managerIds.map((managerId): ManagerPerformance => {
      const reviewItems = feedbackByManager.get(managerId) ?? [];
      const averageRating = this.average(reviewItems);
      const selectedIncome = incomeByManager.get(managerId)?.find((item) => item.currency === this.selectedCurrency())?.amount ?? 0;
      const managerStats = stats[managerId];
      const completedTravelScore = maxCompleted ? (managerStats?.completedTravels ?? 0) / maxCompleted : 0;
      const travelersServedScore = maxTravelers ? (managerStats?.travelersServed ?? 0) / maxTravelers : 0;
      const organizedTravels = managerStats?.organizedTravels ?? 0;
      const cancellationQuality = organizedTravels ? 1 - (managerStats?.cancelledTravels ?? 0) / organizedTravels : 0;
      const travelScore = completedTravelScore * 0.5 + travelersServedScore * 0.3 + cancellationQuality * 0.2;
      const ratingScore = reviewItems.length >= 3 ? averageRating / 5 : 0;
      const incomeScore = maxIncome ? selectedIncome / maxIncome : 0;
      return {
        managerId,
        name: users.get(managerId)?.username ?? `Manager ${managerId.slice(0, 8)}`,
        averageRating,
        reviewCount: reviewItems.length,
        income: incomeByManager.get(managerId) ?? [],
        organizedTravels,
        completedTravels: managerStats?.completedTravels ?? 0,
        cancelledTravels: managerStats?.cancelledTravels ?? 0,
        travelersServed: managerStats?.travelersServed ?? 0,
        score: (0.4 * ratingScore + 0.35 * incomeScore + 0.25 * travelScore) * 100,
      };
    }).sort((a, b) => b.score - a.score || b.reviewCount - a.reviewCount || a.name.localeCompare(b.name));
  });
  protected readonly travelRanking = computed(() => {
    const feedbackByTravel = new Map<string, Feedback[]>();
    for (const item of this.feedback()) {
      const group = feedbackByTravel.get(item.travelId) ?? [];
      group.push(item);
      feedbackByTravel.set(item.travelId, group);
    }
    return this.travels().map(({ travel, subscriptions }) => {
      const earnings = (this.payments()?.earnings ?? []).filter((earning) => earning.travelId === travel.id && earning.status !== 'REVERSED');
      const revenue = this.sumAmounts(earnings.map((earning) => ({ currency: earning.currency, amount: Number(earning.grossAmount) })));
      return {
        travel,
        subscriptions,
        revenue,
        selectedRevenue: revenue.find((item) => item.currency === this.selectedCurrency())?.amount ?? 0,
        reviewCount: feedbackByTravel.get(travel.id)?.length ?? 0,
        average: this.average(feedbackByTravel.get(travel.id) ?? []),
      };
    });
  });
  protected readonly topBySubscriptions = computed(() => [...this.travelRanking()].sort((a, b) => b.subscriptions.length - a.subscriptions.length).slice(0, 5));
  protected readonly topByRevenue = computed(() => [...this.travelRanking()].sort((a, b) => b.selectedRevenue - a.selectedRevenue).slice(0, 5));
  protected readonly historicalTravels = computed(() => this.travelRanking()
    .filter((item) => new Date(`${item.travel.endDate}T23:59:59`).getTime() < Date.now())
    .sort((a, b) => b.travel.endDate.localeCompare(a.travel.endDate)).slice(0, 8));
  protected readonly paymentStatuses = computed(() => {
    const counts = new Map<string, number>();
    for (const transaction of this.payments()?.transactions ?? []) counts.set(transaction.status, (counts.get(transaction.status) ?? 0) + 1);
    return [...counts].sort((a, b) => b[1] - a[1]);
  });
  protected readonly recentTransactions = computed(() => [...(this.payments()?.transactions ?? [])]
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt)).slice(0, 8));
  protected readonly monthlyTrend = computed<TrendMonth[]>(() => {
    const now = new Date();
    const months: TrendMonth[] = [];
    for (let offset = 11; offset >= 0; offset -= 1) {
      const date = new Date(now.getFullYear(), now.getMonth() - offset, 1);
      months.push({ label: date.toLocaleDateString(undefined, { month: 'short' }), platformRevenue: 0, subscriptions: 0, travels: 0 });
    }
    for (const earning of this.payments()?.earnings ?? []) {
      if (earning.status === 'REVERSED' || earning.currency !== this.selectedCurrency()) continue;
      const index = this.monthIndex(earning.createdAt, now);
      if (index >= 0) months[index].platformRevenue += Number(earning.commission);
    }
    for (const subscription of this.allSubscriptions()) {
      const index = this.monthIndex(subscription.createdAt, now);
      if (index >= 0) months[index].subscriptions += 1;
    }
    for (const item of this.travels()) {
      const index = this.monthIndex(item.travel.startDate, now);
      if (index >= 0) months[index].travels += 1;
    }
    return months;
  });
  protected readonly maxMonthlyRevenue = computed(() => Math.max(1, ...this.monthlyTrend().map((item) => item.platformRevenue)));
  protected readonly maxMonthlySubscriptions = computed(() => Math.max(1, ...this.monthlyTrend().flatMap((item) => [item.subscriptions, item.travels])));
  protected readonly maximumSelectedTravelRevenue = computed(() => Math.max(1, ...this.topByRevenue().map((item) => item.selectedRevenue)));
  protected readonly hasSelectedTravelRevenue = computed(() => this.topByRevenue().some((item) => item.selectedRevenue > 0));

  constructor() { this.load(); }

  protected load(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      users: this.adminService.getAllUsers(),
      travels: this.getAllTravels(),
      rankings: this.travelService.adminRankings(),
      feedback: this.feedbackService.getAdminFeedback(),
      payments: this.analyticsService.getOverview(),
    }).pipe(switchMap(({ users, travels, rankings, feedback, payments }) => {
      this.users.set(users);
      this.travelRankings.set(rankings);
      this.feedback.set(feedback);
      this.payments.set(payments);
      this.selectedCurrency.set(payments.earnings[0]?.currency ?? payments.transactions[0]?.currency ?? 'MAD');
      const managerIds = users.filter((user) => user.role === 'TRAVEL_MANAGER').map((user) => String(user.id));
      const subscriptions$ = travels.length
        ? forkJoin(travels.map((travel) => this.subscriptionService.listForTravel(travel.id).pipe(
          catchError(() => of([] as TravelSubscription[])),
        )))
        : of([] as TravelSubscription[][]);
      const managerStats$ = managerIds.length
        ? forkJoin(managerIds.map((managerId) => this.managerService.getStats(managerId).pipe(
          catchError(() => of({
            publishedTravels: 0,
            completedTravels: 0,
            travelersServed: 0,
            organizedTravels: 0,
            cancelledTravels: 0,
          })),
        )))
        : of([] as ManagerStats[]);
      return forkJoin({ subscriptions: subscriptions$, managerStats: managerStats$ }).pipe(
        map(({ subscriptions, managerStats }) => ({
          travels,
          subscriptions,
          managerStats: Object.fromEntries(managerIds.map((id, index) => [id, managerStats[index]])),
        })),
      );
    })).subscribe({
      next: ({ travels, subscriptions, managerStats }) => {
        this.travels.set(travels.map((travel, index) => ({ travel, subscriptions: subscriptions[index] ?? [] })));
        this.managerStats.set(managerStats);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('We could not load the platform overview. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected money(amount: number, currency: string): string {
    try { return new Intl.NumberFormat(undefined, { style: 'currency', currency, maximumFractionDigits: 0 }).format(amount); }
    catch { return `${amount.toFixed(0)} ${currency}`; }
  }

  protected amountText(amounts: Amount[]): string {
    return amounts.length ? amounts.map((item) => this.money(item.amount, item.currency)).join(' · ') : '—';
  }

  protected statusClass(status: string): string { return status.toLowerCase(); }

  protected travelTitle(id: string): string {
    return this.travels().find((item) => item.travel.id === id)?.travel.title ?? `Travel ${id.slice(0, 8)}`;
  }

  private getAllTravels() {
    const pageSize = 100;
    return this.travelService.search({ page: 0, size: pageSize }).pipe(switchMap((first) => {
      if (first.totalPages <= 1) return of(first.content);
      const remaining = Array.from({ length: first.totalPages - 1 }, (_, index) => index + 1);
      return forkJoin(remaining.map((page) => this.travelService.search({ page, size: pageSize })))
        .pipe(map((pages) => [...first.content, ...pages.flatMap((page) => page.content)]));
    }));
  }

  private earningAmounts(select: (earning: AdminEarningSummary) => number): Amount[] {
    return this.sumAmounts((this.payments()?.earnings ?? []).map((earning) => ({
      currency: earning.currency, amount: select(earning),
    })));
  }

  private transactionAmounts(select: (transaction: AdminTransactionSummary) => number): Amount[] {
    return this.sumAmounts((this.payments()?.transactions ?? []).map((transaction) => ({
      currency: transaction.currency, amount: select(transaction),
    })));
  }

  private sumAmounts(amounts: Amount[]): Amount[] {
    const totals = new Map<string, number>();
    for (const item of amounts) totals.set(item.currency, (totals.get(item.currency) ?? 0) + Number(item.amount));
    return [...totals].map(([currency, amount]) => ({ currency, amount }));
  }

  private monthIndex(dateString: string, now: Date): number {
    const date = new Date(dateString);
    for (let index = 0; index < 12; index += 1) {
      const target = new Date(now.getFullYear(), now.getMonth() - (11 - index), 1);
      if (date.getFullYear() === target.getFullYear() && date.getMonth() === target.getMonth()) return index;
    }
    return -1;
  }

  private average(items: Feedback[]): number {
    return items.length ? items.reduce((total, item) => total + item.rating, 0) / items.length : 0;
  }
}
