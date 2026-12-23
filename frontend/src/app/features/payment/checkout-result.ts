import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { CheckoutPayment, CheckoutPaymentStatus } from '../../shared/models/payment';

@Component({
  imports: [RouterLink],
  selector: 'app-checkout-result',
  styleUrl: './checkout-result.css',
  templateUrl: './checkout-result.html',
})
export class CheckoutResult implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly paymentService = inject(CheckoutPaymentService);

  readonly state = signal<'loading' | 'success' | 'pending' | 'failed' | 'cancelled'>('loading');
  readonly message = signal('Checking your payment with PayPal…');
  readonly payment = signal<CheckoutPayment | null>(null);
  readonly paymentId = signal<string | null>(null);
  readonly travelId = signal<string | null>(null);

  ngOnInit(): void {
    this.travelId.set(this.route.snapshot.queryParamMap.get('travelId'));
    if (this.route.snapshot.data['checkoutCancelled'] === true) {
      this.state.set('cancelled');
      this.message.set('Checkout was cancelled. No payment was confirmed. Your place is still held until the timer expires.');
      return;
    }

    const paymentId = this.route.snapshot.queryParamMap.get('paymentId');
    if (!paymentId) {
      this.state.set('failed');
      this.message.set('We could not find the payment to confirm. Open your profile and try checkout again.');
      return;
    }
    this.paymentId.set(paymentId);
    this.capture(paymentId);
  }

  retry(): void {
    const paymentId = this.paymentId();
    if (paymentId) this.capture(paymentId);
  }

  private capture(paymentId: string): void {
    this.state.set('loading');
    this.message.set('Confirming your payment securely…');
    this.paymentService.capture(paymentId).subscribe({
      next: (payment) => this.showPaymentResult(payment),
      error: (error: unknown) => {
        this.state.set('failed');
        this.message.set(this.errorMessage(error));
      },
    });
  }

  private showPaymentResult(payment: CheckoutPayment): void {
    this.payment.set(payment);
    const status: CheckoutPaymentStatus = payment.status;
    if (status === 'SUCCEEDED') {
      this.state.set('success');
      this.message.set('Your payment is complete and your travel place is confirmed.');
    } else if (status === 'PROCESSING' || status === 'CREATED') {
      this.state.set('pending');
      this.message.set('PayPal is still processing this payment. You can check again in a moment.');
    } else {
      this.state.set('failed');
      this.message.set(payment.failureReason || `Payment status: ${status.replaceAll('_', ' ').toLowerCase()}.`);
    }
  }

  private errorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      const backendMessage = error.error && typeof error.error.message === 'string'
        ? error.error.message.trim()
        : '';
      if (backendMessage) return backendMessage;
      if (error.status === 0) return 'We could not reach the payment service. Check your connection and try again.';
      if (error.status === 401 || error.status === 403) return 'Your session may have expired. Sign in again to check this payment.';
      if (error.status >= 500) return 'We could not confirm the payment yet. It is safe to check again.';
    }
    return 'We could not confirm the payment yet. Please try again.';
  }
}
