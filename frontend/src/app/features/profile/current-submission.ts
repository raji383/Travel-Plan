import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { CheckoutRedirectService } from '../../core/services/checkout-redirect.service';
import { CheckoutPaymentMethod, PaymentProvider } from '../../shared/models/payment';

import { TravelSubscription } from '../../shared/models/subscription';
import { ConfirmDialog } from '../../shared/components/confirm-dialog/confirm-dialog';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink, ConfirmDialog],
  selector: 'app-current-submission',
  styleUrl: './current-submission.css',
  templateUrl: './current-submission.html',
})
export class CurrentSubmission {
  private readonly checkoutPayments = inject(CheckoutPaymentService);
  private readonly checkoutRedirect = inject(CheckoutRedirectService);
  readonly submission = input.required<TravelSubscription>();
  readonly cancelling = input(false);
  readonly cancel = output<string>();
  readonly confirmCancelOpen = signal(false);
  readonly paymentInfoOpen = signal(false);
  readonly creatingPayment = signal(false);
  readonly paymentError = signal('');

  readonly checkoutPaymentMethods = CheckoutPaymentMethod;

  togglePaymentInfo(): void {
    this.paymentInfoOpen.update((open) => !open);
    if (!this.paymentInfoOpen()) this.paymentError.set('');
  }

  startPayment(method: CheckoutPaymentMethod): void {
    if (this.creatingPayment()) return;

    this.creatingPayment.set(true);
    this.paymentError.set('');
    this.checkoutPayments.create({
      subscriptionId: this.submission().id,
      method,
      provider: PaymentProvider.PAYPAL,
    }).subscribe({
      next: (payment) => {
        if (!payment.approveUrl) {
          this.paymentError.set('PayPal did not return a checkout link. Please try again.');
        } else {
          this.checkoutRedirect.go(payment.approveUrl);
        }
        this.creatingPayment.set(false);
      },
      error: (error: unknown) => {
        this.paymentError.set(this.paymentErrorMessage(error));
        this.creatingPayment.set(false);
      },
    });
  }

  private paymentErrorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      const backendMessage = error.error && typeof error.error.message === 'string'
        ? error.error.message.trim()
        : '';
      if (backendMessage) return backendMessage;
      if (error.status === 0) return 'Payment service is unreachable. Check your connection and try again.';
      if (error.status === 401 || error.status === 403) return 'Your session may have expired. Sign in and try again.';
      if (error.status === 429) return 'Please wait before starting another payment attempt.';
      if (error.status >= 500) return 'The payment service is temporarily unavailable. Please try again.';
    }
    return 'We could not start checkout. Please try again.';
  }

  requestCancellation(): void {
    this.confirmCancelOpen.set(true);
  }

  confirmCancellation(): void {
    this.confirmCancelOpen.set(false);
    this.cancel.emit(this.submission().id);
  }

  dismissCancellation(): void {
    this.confirmCancelOpen.set(false);
  }
}
