import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { FeedbackService } from '../../core/services/feedback.service';
import { ManagerService } from '../../core/services/manager.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { Feedback } from '../../shared/models/feedback';
import { ManagerEarningsResponse } from '../../shared/models/manager';
import { TravelSubscription } from '../../shared/models/subscription';
import { TravelResponse } from '../../shared/models/travel';

interface CurrencyAmount { currency: string; amount: number; }
interface TravelPerformance {
  travel: TravelResponse;
  subscriptions: TravelSubscription[];
  subscriberCount: number;
  confirmed: number;
  capacity: number | null;
  availableSeats: number | null;
  revenue: CurrencyAmount[];
  feedbackCount: number;
  averageRating: number | null;
  cancellationRate: number;
}
interface MonthPoint { label: string; revenue: number; earnings: number; }
type PerformanceFilter = 'all' | 'published' | 'upcoming' | 'completed' | 'needs-attention';
type PerformanceSort = 'revenue-desc' | 'revenue-asc' | 'confirmed-desc' | 'rating-desc' | 'rating-asc' | 'cancellation-desc' | 'cancellation-asc' | 'title';

@Component({
  selector: 'app-manager-statistics',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './manager-statistics.html',
  styleUrl: './manager-statistics.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ManagerStatistics {
  private readonly feedbackService = inject(FeedbackService);
  private readonly managerService = inject(ManagerService);
  private readonly subscriptionService = inject(SubscriptionService);

  protected readonly feedback = signal<Feedback[]>([]);
  protected readonly travels = signal<TravelResponse[]>([]);
  protected readonly earningsData = signal<ManagerEarningsResponse | null>(null);
  protected readonly performance = signal<TravelPerformance[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly selectedCurrency = signal('MAD');
  protected readonly travelQuery = signal('');
  protected readonly performanceFilter = signal<PerformanceFilter>('all');
  protected readonly performanceSort = signal<PerformanceSort>('revenue-desc');

  protected readonly currencies = computed(() => {
    const values = new Set<string>();
    for (const earning of this.earningsData()?.earnings ?? []) values.add(earning.currency);
    for (const travel of this.travels()) values.add(travel.currency);
    return [...values].sort();
  });
  protected readonly totalRevenue = computed(() => this.amounts((earning) => earning.grossAmount));
  protected readonly totalRefunds = computed(() => this.amounts((earning) => earning.status === 'REVERSED' ? earning.grossAmount : 0));
  protected readonly netRevenue = computed(() => this.amounts((earning) => earning.status !== 'REVERSED' ? earning.grossAmount : 0));
  protected readonly platformCommission = computed(() => this.amounts((earning) => earning.status !== 'REVERSED' ? earning.commission : 0));
  protected readonly managerEarnings = computed(() => this.amounts((earning) => earning.status !== 'REVERSED' ? earning.netAmount : 0));
  protected readonly paidEarnings = computed(() => this.amounts((earning) => earning.status === 'PAID' ? earning.netAmount : 0));
  protected readonly pendingPayouts = computed(() => this.amounts((earning) => ['PENDING', 'PROCESSING'].includes(earning.status) ? earning.netAmount : 0));
  protected readonly subscriptions = computed(() => this.performance().flatMap((item) => item.subscriptions));
  protected readonly activeTravelers = computed(() => this.subscriptions().filter((item) => item.status === 'CONFIRMED').length);
  protected readonly publishedCount = computed(() => this.travels().filter((travel) => travel.status === 'PUBLISHED').length);
  protected readonly completedCount = computed(() => this.travels().filter((travel) => new Date(`${travel.endDate}T23:59:59`).getTime() < Date.now()).length);
  protected readonly cancelledSubscriptions = computed(() => this.subscriptions().filter((item) => item.status === 'CANCELLED').length);
  protected readonly cancellationRate = computed(() => {
    const total = this.subscriptions().length;
    return total ? this.cancelledSubscriptions() / total * 100 : 0;
  });
  protected readonly averageRating = computed(() => {
    const list = this.feedback();
    return list.length ? list.reduce((sum, item) => sum + item.rating, 0) / list.length : 0;
  });
  protected readonly groups = computed(() => {
    const titles = new Map(this.travels().map((travel) => [travel.id, travel.title]));
    const byTravel = new Map<string, Feedback[]>();
    for (const item of this.feedback()) {
      const group = byTravel.get(item.travelId) ?? [];
      group.push(item);
      byTravel.set(item.travelId, group);
    }
    return [...byTravel.entries()].map(([travelId, reviews]) => ({
      travelId,
      title: titles.get(travelId) ?? `Travel ${travelId.slice(0, 8)}`,
      reviews: [...reviews].sort((a, b) => b.createdAt.localeCompare(a.createdAt)),
      average: reviews.reduce((sum, item) => sum + item.rating, 0) / reviews.length,
    })).sort((a, b) => b.reviews[0].createdAt.localeCompare(a.reviews[0].createdAt));
  });
  protected readonly monthly = computed<MonthPoint[]>(() => {
    const now = new Date();
    const months: MonthPoint[] = [];
    for (let offset = 11; offset >= 0; offset -= 1) {
      const date = new Date(now.getFullYear(), now.getMonth() - offset, 1);
      months.push({ label: date.toLocaleDateString(undefined, { month: 'short' }), revenue: 0, earnings: 0 });
    }
    for (const item of this.earningsData()?.earnings ?? []) {
      if (item.currency !== this.selectedCurrency() || item.status === 'REVERSED') continue;
      const date = new Date(item.createdAt);
      const index = months.findIndex((_, i) => {
        const target = new Date(now.getFullYear(), now.getMonth() - (11 - i), 1);
        return target.getFullYear() === date.getFullYear() && target.getMonth() === date.getMonth();
      });
      if (index >= 0) {
        months[index].revenue += Number(item.grossAmount);
        months[index].earnings += Number(item.netAmount);
      }
    }
    return months;
  });
  protected readonly chartMax = computed(() => Math.max(1, ...this.monthly().map((month) => month.revenue)));
  protected readonly recentSubscriptions = computed(() => [...this.subscriptions()].sort((a, b) => b.createdAt.localeCompare(a.createdAt)).slice(0, 6));
  protected readonly recentPayouts = computed(() => [...(this.earningsData()?.payouts ?? [])].sort((a, b) => b.createdAt.localeCompare(a.createdAt)).slice(0, 5));
  protected readonly performanceInCurrency = computed(() => [...this.performance()]
    .filter((item) => this.travelRevenue(item) > 0)
    .sort((a, b) => this.travelRevenue(b) - this.travelRevenue(a)));
  protected readonly performanceMax = computed(() => Math.max(1, ...this.performanceInCurrency().map((item) => this.travelRevenue(item))));
  protected readonly visiblePerformance = computed(() => {
    const query = this.travelQuery().trim().toLocaleLowerCase();
    const today = new Date().toISOString().slice(0, 10);
    const filter = this.performanceFilter();
    const result = this.performance().filter((item) => {
      if (query && !item.travel.title.toLocaleLowerCase().includes(query)) return false;
      if (filter === 'published' && item.travel.status !== 'PUBLISHED') return false;
      if (filter === 'upcoming' && item.travel.endDate < today) return false;
      if (filter === 'completed' && item.travel.endDate >= today) return false;
      if (filter === 'needs-attention' && item.feedbackCount > 0 && item.averageRating !== null && item.averageRating >= 3 && item.cancellationRate < 25) return false;
      return true;
    });
    const sort = this.performanceSort();
    return result.sort((a, b) => {
      switch (sort) {
        case 'revenue-desc': return this.travelRevenue(b) - this.travelRevenue(a) || a.travel.title.localeCompare(b.travel.title);
        case 'revenue-asc': return this.travelRevenue(a) - this.travelRevenue(b) || a.travel.title.localeCompare(b.travel.title);
        case 'confirmed-desc': return b.confirmed - a.confirmed || a.travel.title.localeCompare(b.travel.title);
        case 'rating-desc': return (b.averageRating ?? -1) - (a.averageRating ?? -1) || a.travel.title.localeCompare(b.travel.title);
        case 'rating-asc': return (a.averageRating ?? 6) - (b.averageRating ?? 6) || a.travel.title.localeCompare(b.travel.title);
        case 'cancellation-desc': return b.cancellationRate - a.cancellationRate || a.travel.title.localeCompare(b.travel.title);
        case 'cancellation-asc': return a.cancellationRate - b.cancellationRate || a.travel.title.localeCompare(b.travel.title);
        case 'title': return a.travel.title.localeCompare(b.travel.title);
      }
    });
  });

  constructor() { this.load(); }

  protected load(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      travels: this.managerService.getMyTravels(),
      earnings: this.managerService.getMyEarnings(),
      feedback: this.feedbackService.getManagerFeedback(),
    }).subscribe({
      next: ({ travels, earnings, feedback }) => {
        this.travels.set(travels);
        this.earningsData.set(earnings);
        this.feedback.set(feedback);
        const currencies = [...new Set(earnings.earnings.map((item) => item.currency))];
        this.selectedCurrency.set(currencies[0] ?? travels[0]?.currency ?? 'MAD');
        if (!travels.length) {
          this.performance.set([]);
          this.loading.set(false);
          return;
        }
        const feedbackByTravel = new Map<string, Feedback[]>();
        for (const item of feedback) feedbackByTravel.set(item.travelId, [...(feedbackByTravel.get(item.travelId) ?? []), item]);
        forkJoin(travels.map((travel) => forkJoin({
          subscriptions: this.subscriptionService.listForTravel(travel.id).pipe(catchError(() => of([] as TravelSubscription[]))),
          availability: this.subscriptionService.availability(travel.id).pipe(catchError(() => of(null))),
        }).pipe(map(({ subscriptions, availability }) => {
          const reviews = feedbackByTravel.get(travel.id) ?? [];
          return {
            travel,
            subscriptions,
            subscriberCount: new Set(subscriptions.map((item) => item.travelerId)).size,
            confirmed: subscriptions.filter((item) => item.status === 'CONFIRMED').length,
            capacity: availability?.capacity ?? null,
            availableSeats: availability?.available ?? null,
            revenue: this.sumByCurrency(earnings.earnings.filter((item) => item.travelId === travel.id && item.status !== 'REVERSED')
              .map((item) => ({ currency: item.currency, amount: Number(item.grossAmount) }))),
            feedbackCount: reviews.length,
            averageRating: reviews.length ? reviews.reduce((sum, item) => sum + item.rating, 0) / reviews.length : null,
            cancellationRate: subscriptions.length ? subscriptions.filter((item) => item.status === 'CANCELLED').length / subscriptions.length * 100 : 0,
          };
        })))).subscribe((items) => {
          this.performance.set(items);
          this.loading.set(false);
        });
      },
      error: () => {
        this.error.set('We could not load your manager dashboard. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected formatMoney(amount: number, currency: string): string {
    try { return new Intl.NumberFormat(undefined, { style: 'currency', currency, maximumFractionDigits: 0 }).format(amount); }
    catch { return `${amount.toFixed(0)} ${currency}`; }
  }

  protected values(items: CurrencyAmount[]): string {
    return items.length ? items.map((item) => this.formatMoney(item.amount, item.currency)).join(' · ') : '—';
  }

  protected statusClass(status: string): string {
    return status.toLowerCase();
  }

  protected mapValues(amounts: Record<string, number>): string {
    return Object.entries(amounts).filter(([, amount]) => amount !== 0)
      .map(([currency, amount]) => this.formatMoney(Number(amount), currency)).join(' · ') || '—';
  }

  protected travelRevenue(item: TravelPerformance): number {
    return item.revenue.find((amount) => amount.currency === this.selectedCurrency())?.amount ?? 0;
  }

  protected occupancy(item: TravelPerformance): number {
    const totalCapacity = item.capacity ?? 0;
    if (totalCapacity <= 0) return 0;
    return Math.min(100, Math.round(item.confirmed / totalCapacity * 100));
  }

  protected ratingCount(rating: number): number {
    return this.feedback().filter((item) => item.rating === rating).length;
  }

  protected travelTitle(travelId: string): string {
    return this.travels().find((travel) => travel.id === travelId)?.title ?? `Travel ${travelId.slice(0, 8)}`;
  }

  private amounts(value: (earning: ManagerEarningsResponse['earnings'][number]) => number): CurrencyAmount[] {
    const sums = new Map<string, number>();
    for (const earning of this.earningsData()?.earnings ?? []) {
      sums.set(earning.currency, (sums.get(earning.currency) ?? 0) + value(earning));
    }
    return [...sums].map(([currency, amount]) => ({ currency, amount }));
  }

  private sumByCurrency(amounts: CurrencyAmount[]): CurrencyAmount[] {
    const sums = new Map<string, number>();
    for (const item of amounts) sums.set(item.currency, (sums.get(item.currency) ?? 0) + item.amount);
    return [...sums].map(([currency, amount]) => ({ currency, amount }));
  }
}
