import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { ReportService } from '../../core/services/report.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { CheckoutPayment, CheckoutPaymentStatus } from '../../shared/models/payment';
import { TravelerStats, TravelSubscription } from '../../shared/models/subscription';
import { TravelDetailResponse } from '../../shared/models/travel';
import { Report } from '../../shared/models/report';

interface MonthSpend { label: string; amounts: Record<string, number>; }
interface CurrencyTotal { currency: string; amount: number; }

@Component({
  imports: [DatePipe],
  selector: 'app-my-stats',
  templateUrl: './my-stats.html',
  styleUrl: './my-stats.css',
})
export class MyStats implements OnInit {
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly paymentService = inject(CheckoutPaymentService);
  private readonly reportService = inject(ReportService);
  private readonly travelService = inject(TravelService);

  readonly subscriptions = signal<TravelSubscription[]>([]);
  readonly travelerStats = signal<TravelerStats | null>(null);
  readonly payments = signal<CheckoutPayment[]>([]);
  readonly reports = signal<Report[]>([]);
  readonly travelDetails = signal<Record<string, TravelDetailResponse>>({});
  readonly loading = signal(true);
  readonly error = signal('');

  readonly captured = computed(() => this.payments().filter((payment) => payment.status === 'SUCCEEDED'));
  readonly preferredPaymentMethod = computed(() => {
    const counts = new Map<string, { count: number; mostRecent: number }>();
    for (const payment of this.captured()) {
      const value = counts.get(payment.method) ?? { count: 0, mostRecent: 0 };
      value.count += 1;
      value.mostRecent = Math.max(value.mostRecent, new Date(payment.completedAt ?? payment.createdAt).getTime());
      counts.set(payment.method, value);
    }
    return [...counts.entries()].sort((a, b) => b[1].count - a[1].count || b[1].mostRecent - a[1].mostRecent)[0]?.[0] ?? null;
  });
  readonly refunded = computed(() => this.payments().filter((payment) => payment.status === 'REFUNDED'));
  readonly spending = computed(() => this.totals(this.captured()));
  readonly refunds = computed(() => this.totals(this.refunded()));
  readonly netSpending = computed(() => {
    const refunds = new Map(this.refunds().map((item) => [item.currency, item.amount]));
    return this.spending().map((item) => ({ currency: item.currency, amount: item.amount - (refunds.get(item.currency) ?? 0) }));
  });
  readonly confirmedCount = computed(() => this.subscriptions().filter((item) => item.status === 'CONFIRMED').length);
  readonly cancelledCount = computed(() => this.travelerStats()?.cancellations
    ?? this.subscriptions().filter((item) => item.status === 'CANCELLED').length);
  readonly submittedReportCount = computed(() => this.reports().length);
  readonly pendingReportCount = computed(() => this.reports().filter((report) => ['PENDING', 'REVIEWED'].includes(report.status)).length);
  readonly resolvedReportCount = computed(() => this.reports().filter((report) => ['RESOLVED', 'REJECTED'].includes(report.status)).length);
  readonly completedCount = computed(() => this.subscriptions().filter((item) => {
    const endDate = item.travelEndDate ?? this.travelDetails()[item.travelId]?.endDate;
    return item.status === 'CONFIRMED' && !!endDate && new Date(`${endDate}T23:59:59`).getTime() < Date.now();
  }).length);
  readonly completedTripsCount = computed(() => this.travelerStats()?.pastTrips ?? this.completedCount());
  readonly upcomingCount = computed(() => this.subscriptions().filter((item) => {
    const startDate = item.travelStartDate ?? this.travelDetails()[item.travelId]?.startDate;
    return item.status === 'CONFIRMED' && !!startDate && new Date(`${startDate}T00:00:00`).getTime() >= Date.now();
  }).length);
  readonly averageCost = computed(() => {
    const byCurrency = new Map<string, { total: number; count: number }>();
    const confirmedIds = new Set(this.subscriptions().filter((item) => item.status === 'CONFIRMED').map((item) => item.id));
    for (const payment of this.captured()) {
      if (!confirmedIds.has(payment.subscriptionId)) continue;
      const value = byCurrency.get(payment.currency) ?? { total: 0, count: 0 };
      value.total += Number(payment.amount);
      value.count += 1;
      byCurrency.set(payment.currency, value);
    }
    return [...byCurrency].map(([currency, value]) => ({ currency, amount: value.total / value.count }));
  });
  readonly monthlySpend = computed<MonthSpend[]>(() => {
    const months: MonthSpend[] = [];
    const now = new Date();
    for (let offset = 5; offset >= 0; offset -= 1) {
      const date = new Date(now.getFullYear(), now.getMonth() - offset, 1);
      months.push({ label: date.toLocaleDateString(undefined, { month: 'short' }), amounts: {} });
    }
    for (const payment of this.captured()) {
      const date = new Date(payment.completedAt ?? payment.createdAt);
      const index = months.findIndex((_, i) => {
        const target = new Date(now.getFullYear(), now.getMonth() - (5 - i), 1);
        return date.getFullYear() === target.getFullYear() && date.getMonth() === target.getMonth();
      });
      if (index >= 0) months[index].amounts[payment.currency] = (months[index].amounts[payment.currency] ?? 0) + Number(payment.amount);
    }
    return months;
  });
  readonly currencies = computed(() => [...new Set([...this.spending(), ...this.refunds()].map((item) => item.currency))]);
  readonly transportCounts = computed(() => {
    const counts: Record<string, number> = {};
    for (const subscription of this.subscriptions()) {
      if (subscription.status !== 'CONFIRMED') continue;
      for (const transport of this.travelDetails()[subscription.travelId]?.transportations ?? []) {
        counts[transport.type] = (counts[transport.type] ?? 0) + 1;
      }
    }
    return Object.entries(counts).sort((a, b) => b[1] - a[1]);
  });
  readonly recentSubscriptions = computed(() => [...this.subscriptions()].sort((a, b) => b.createdAt.localeCompare(a.createdAt)).slice(0, 6));

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      subscriptions: this.subscriptionService.listMine(),
      stats: this.subscriptionService.statsMine().pipe(catchError(() => of(null))),
      payments: this.paymentService.listMine(),
      reports: this.reportService.getMyReports(),
    }).subscribe({
      next: ({ subscriptions, stats, payments, reports }) => {
        this.subscriptions.set(subscriptions);
        this.travelerStats.set(stats);
        this.payments.set(payments);
        this.reports.set(reports);
        if (subscriptions.length === 0) {
          this.travelDetails.set({});
          this.loading.set(false);
          return;
        }
        const publiclyAvailable = subscriptions.filter((item) => item.travelStatus === 'PUBLISHED');
        if (!publiclyAvailable.length) {
          this.travelDetails.set({});
          this.loading.set(false);
          return;
        }
        forkJoin(publiclyAvailable.map((item) => this.travelService.getTravelById(item.travelId).pipe(catchError(() => of(null)))))
          .subscribe((details) => {
            const mapped: Record<string, TravelDetailResponse> = {};
            details.forEach((detail) => { if (detail) mapped[detail.id] = detail; });
            this.travelDetails.set(mapped);
            this.loading.set(false);
          });
      },
      error: () => {
        this.error.set('We could not load your dashboard. Please try again.');
        this.loading.set(false);
      },
    });
  }

  money(amount: number, currency: string): string {
    try { return new Intl.NumberFormat(undefined, { style: 'currency', currency, maximumFractionDigits: 0 }).format(amount); }
    catch { return `${amount.toFixed(0)} ${currency}`; }
  }

  statusLabel(status: CheckoutPaymentStatus | string): string {
    return ({ SUCCEEDED: 'Paid', REFUNDED: 'Refunded', REFUND_PENDING: 'Refund pending', REFUND_FAILED: 'Refund failed', PROCESSING: 'Processing', CREATED: 'Pending', FAILED: 'Failed', CANCELLED: 'Cancelled' } as Record<string, string>)[status] ?? status;
  }

  paymentFor(subscriptionId: string): CheckoutPayment | undefined {
    return this.payments().find((payment) => payment.subscriptionId === subscriptionId);
  }

  maxFor(currency: string): number {
    return Math.max(0, ...this.monthlySpend().map((month) => month.amounts[currency] ?? 0));
  }

  private totals(payments: CheckoutPayment[]): CurrencyTotal[] {
    const totals = new Map<string, number>();
    for (const payment of payments) totals.set(payment.currency, (totals.get(payment.currency) ?? 0) + Number(payment.amount));
    return [...totals].map(([currency, amount]) => ({ currency, amount }));
  }
}
