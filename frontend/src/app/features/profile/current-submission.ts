import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { TravelSubscription } from '../../shared/models/subscription';
import { ConfirmDialog } from '../../shared/components/confirm-dialog/confirm-dialog';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink, ConfirmDialog],
  selector: 'app-current-submission',
  styleUrl: './current-submission.css',
  templateUrl: './current-submission.html',
})
export class CurrentSubmission {
  readonly submission = input.required<TravelSubscription>();
  readonly cancelling = input(false);
  readonly cancel = output<string>();
  readonly confirmCancelOpen = signal(false);
  readonly paymentInfoOpen = signal(false);

  togglePaymentInfo(): void {
    this.paymentInfoOpen.update((open) => !open);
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
