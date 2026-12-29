import { Component, OnInit, inject, signal } from '@angular/core';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { PaymentStats } from '../../shared/models/payment';
import { TravelerStats } from '../../shared/models/subscription';

@Component({
  selector: 'app-my-stats',
  templateUrl: './my-stats.html',
  styleUrl: './my-stats.css',
})
export class MyStats implements OnInit {
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly paymentService = inject(CheckoutPaymentService);

  readonly travelStats = signal<TravelerStats | null>(null);
  readonly paymentStats = signal<PaymentStats | null>(null);
  readonly travelLoading = signal(true);
  readonly paymentLoading = signal(true);
  readonly travelError = signal('');
  readonly paymentError = signal('');

  ngOnInit(): void {
    this.loadTravelStats();
    this.loadPaymentStats();
  }

  loadTravelStats(): void {
    this.travelLoading.set(true);
    this.travelError.set('');
    this.subscriptionService.statsMine().subscribe({
      next: (stats) => this.travelStats.set(stats),
      error: () => {
        this.travelError.set('We could not load your travel stats. Please try again.');
        this.travelLoading.set(false);
      },
      complete: () => this.travelLoading.set(false),
    });
  }

  loadPaymentStats(): void {
    this.paymentLoading.set(true);
    this.paymentError.set('');
    this.paymentService.statsMine().subscribe({
      next: (stats) => this.paymentStats.set(stats),
      error: () => {
        this.paymentError.set('We could not load your payment stats. Please try again.');
        this.paymentLoading.set(false);
      },
      complete: () => this.paymentLoading.set(false),
    });
  }
}
