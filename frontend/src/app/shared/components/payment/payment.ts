
import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';

import {
  PaymentGateway,
  PaymentProvider,
  PaymentEnvironment,
  CreatePaymentGatewayRequest,
  UpdatePaymentGatewayRequest,
} from '../../models/payment';

import { PaymentGatewayService } from '../../../core/services/payment.service';

@Component({
  selector: 'app-payment',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './payment.html',
  styleUrl: './payment.css',
})
export class Payment implements OnInit {
  readonly gateways = signal<PaymentGateway[]>([]);
  readonly isLoading = signal(true);
  readonly loadError = signal('');
  readonly formError = signal('');

  readonly showForm = signal(false);
  readonly isSaving = signal(false);
  readonly editingGatewayId = signal<string | null>(null);

  readonly providers = Object.values(PaymentProvider);
  readonly environments = Object.values(PaymentEnvironment);

  private readonly paymentService = inject(PaymentGatewayService);

  readonly gatewayForm = new FormGroup({
    provider: new FormControl<PaymentProvider>(PaymentProvider.STRIPE, {
      nonNullable: true,
      validators: [Validators.required],
    }),
    displayName: new FormControl('', {
      nonNullable: true,
      validators: [
        Validators.required,
        Validators.maxLength(100),
      ],
    }),
    environment: new FormControl<PaymentEnvironment>(
      PaymentEnvironment.SANDBOX,
      {
        nonNullable: true,
        validators: [Validators.required],
      },
    ),
    enabled: new FormControl(false, {
      nonNullable: true,
    }),
  });

  ngOnInit(): void {
    this.fetchGateways();
  }

  fetchGateways(): void {
    this.isLoading.set(true);
    this.loadError.set('');

    this.paymentService.getAllGateways().subscribe({
      next: (gateways) => {
        this.gateways.set(gateways);
        this.isLoading.set(false);
      },
      error: () => {
        this.loadError.set(
          'Unable to load payment gateways. Please try again.',
        );
        this.isLoading.set(false);
      },
    });
  }

  openCreateForm(): void {
    this.editingGatewayId.set(null);
    this.formError.set('');

    this.gatewayForm.reset({
      provider: PaymentProvider.STRIPE,
      displayName: '',
      environment: PaymentEnvironment.SANDBOX,
      enabled: false,
    });

    this.showForm.set(true);
  }

  editGateway(gateway: PaymentGateway): void {
    this.editingGatewayId.set(gateway.id);
    this.formError.set('');

    this.gatewayForm.reset({
      provider: gateway.provider,
      displayName: gateway.displayName,
      environment: gateway.environment,
      enabled: gateway.enabled,
    });

    this.showForm.set(true);
  }

  closeForm(): void {
    if (this.isSaving()) {
      return;
    }

    this.showForm.set(false);
    this.editingGatewayId.set(null);
    this.formError.set('');
  }

  submitForm(): void {
    if (this.isSaving()) {
      return;
    }

    if (this.gatewayForm.invalid) {
      this.gatewayForm.markAllAsTouched();
      return;
    }

    const values = this.gatewayForm.getRawValue();
    const gatewayId = this.editingGatewayId();

    this.isSaving.set(true);
    this.formError.set('');

    if (gatewayId === null) {
      const request: CreatePaymentGatewayRequest = {
        provider: values.provider,
        displayName: values.displayName.trim(),
        environment: values.environment,
        enabled: values.enabled,
      };

      this.paymentService.createGateway(request).subscribe({
        next: (gateway) => {
          this.gateways.update((items) => [...items, gateway]);
          this.finishSaving();
        },
        error: () => {
          this.handleSaveError(
            'Unable to create payment gateway. Please check the details.',
          );
        },
      });

      return;
    }

    const request: UpdatePaymentGatewayRequest = {
      provider: values.provider,
      displayName: values.displayName.trim(),
      environment: values.environment,
      enabled: values.enabled,
    };

    this.paymentService.updateGateway(gatewayId, request).subscribe({
      next: (gateway) => {
        this.gateways.update((items) =>
          items.map((item) =>
            item.id === gatewayId ? gateway : item,
          ),
        );
        this.finishSaving();
      },
      error: () => {
        this.handleSaveError(
          'Unable to update payment gateway. Please try again.',
        );
      },
    });
  }

  deleteGateway(gateway: PaymentGateway): void {
    const confirmed = window.confirm(
      `Are you sure you want to delete "${gateway.displayName}"?`,
    );

    if (!confirmed) {
      return;
    }

    this.paymentService.deleteGateway(gateway.id).subscribe({
      next: () => {
        this.gateways.update((items) =>
          items.filter((item) => item.id !== gateway.id),
        );
      },
      error: () => {
        this.loadError.set(
          'Unable to delete payment gateway. Please try again.',
        );
      },
    });
  }

  private finishSaving(): void {
    this.isSaving.set(false);
    this.showForm.set(false);
    this.editingGatewayId.set(null);
    this.gatewayForm.reset({
      provider: PaymentProvider.STRIPE,
      displayName: '',
      environment: PaymentEnvironment.SANDBOX,
      enabled: false,
    });
  }
  get activeGatewayCount(): number {
    return this.gateways().filter((gateway) => gateway.enabled).length;
  }
  private handleSaveError(message: string): void {
    this.isSaving.set(false);
    this.formError.set(message);
  }
}
