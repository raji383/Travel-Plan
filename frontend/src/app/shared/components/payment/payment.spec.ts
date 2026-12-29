import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import {
  PaymentEnvironment,
  PaymentGateway,
  PaymentProvider,
} from '../../models/payment';
import { PaymentGatewayService } from '../../../core/services/payment.service';
import { Payment } from './payment';

describe('Payment', () => {
  let component: Payment;
  let fixture: ComponentFixture<Payment>;
  let paymentService: {
    getAllGateways: ReturnType<typeof vi.fn>;
    getGatewayById: ReturnType<typeof vi.fn>;
    createGateway: ReturnType<typeof vi.fn>;
    updateGateway: ReturnType<typeof vi.fn>;
    deleteGateway: ReturnType<typeof vi.fn>;
  };

  const gateway: PaymentGateway = {
    id: 'gateway-id',
    provider: PaymentProvider.PAYPAL,
    displayName: 'PayPal Gateway',
    environment: PaymentEnvironment.SANDBOX,
    enabled: true,
    createdAt: '2026-01-01T10:00:00',
    updatedAt: '2026-01-01T10:00:00',
  };

  const createdGateway: PaymentGateway = {
    ...gateway,
    id: 'new-gateway-id',
    displayName: 'New PayPal Gateway',
  };

  const updatedGateway: PaymentGateway = {
    ...gateway,
    displayName: 'Updated PayPal Gateway',
  };

  beforeEach(async () => {
    paymentService = {
      getAllGateways: vi.fn().mockReturnValue(of([gateway])),
      getGatewayById: vi.fn(),
      createGateway: vi.fn().mockReturnValue(of(createdGateway)),
      updateGateway: vi.fn().mockReturnValue(of(updatedGateway)),
      deleteGateway: vi.fn().mockReturnValue(of(undefined)),
    };

    await TestBed.configureTestingModule({
      imports: [Payment],
      providers: [
        { provide: PaymentGatewayService, useValue: paymentService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Payment);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
    expect(component.gateways()).toEqual([gateway]);
    expect(component.isLoading()).toBe(false);
  });

  it('offers only payment providers that have processors', () => {
    expect(component.providers).toEqual([PaymentProvider.CARD, PaymentProvider.PAYPAL]);
  });

  it('shows a load error and can retry loading gateways', () => {
    paymentService.getAllGateways
      .mockReturnValueOnce(throwError(() => new Error('request failed')))
      .mockReturnValueOnce(of([gateway, createdGateway]));

    component.fetchGateways();

    expect(component.loadError()).toBe(
      'Unable to load payment gateways. Please try again.',
    );
    expect(component.isLoading()).toBe(false);

    component.fetchGateways();

    expect(component.loadError()).toBe('');
    expect(component.gateways()).toEqual([gateway, createdGateway]);
    expect(component.isLoading()).toBe(false);
  });

  it('opens a clean create form after editing a gateway', () => {
    component.editGateway(gateway);
    component.formError.set('Previous error');

    component.openCreateForm();

    expect(component.showForm()).toBe(true);
    expect(component.editingGatewayId()).toBeNull();
    expect(component.formError()).toBe('');
    expect(component.gatewayForm.getRawValue()).toEqual({
      provider: PaymentProvider.CARD,
      displayName: '',
      environment: PaymentEnvironment.SANDBOX,
      enabled: false,
    });
  });

  it('populates the form when editing a gateway', () => {
    component.editGateway(gateway);

    expect(component.showForm()).toBe(true);
    expect(component.editingGatewayId()).toBe(gateway.id);
    expect(component.gatewayForm.getRawValue()).toEqual({
      provider: gateway.provider,
      displayName: gateway.displayName,
      environment: gateway.environment,
      enabled: gateway.enabled,
    });
  });

  it('does not close the form while saving and resets it otherwise', () => {
    component.openCreateForm();
    component.formError.set('Save error');
    component.isSaving.set(true);

    component.closeForm();

    expect(component.showForm()).toBe(true);
    expect(component.formError()).toBe('Save error');

    component.isSaving.set(false);
    component.closeForm();

    expect(component.showForm()).toBe(false);
    expect(component.editingGatewayId()).toBeNull();
    expect(component.formError()).toBe('');
  });

  it('marks invalid fields and prevents submitting while saving', () => {
    component.openCreateForm();
    component.submitForm();

    expect(component.gatewayForm.controls.displayName.touched).toBe(true);
    expect(paymentService.createGateway).not.toHaveBeenCalled();

    component.gatewayForm.controls.displayName.setValue('PayPal Gateway');
    component.isSaving.set(true);
    component.submitForm();

    expect(paymentService.createGateway).not.toHaveBeenCalled();
  });

  it('creates a gateway with a trimmed name and closes the form on success', () => {
    component.openCreateForm();
    component.gatewayForm.setValue({
      provider: PaymentProvider.PAYPAL,
      displayName: '  New PayPal Gateway  ',
      environment: PaymentEnvironment.SANDBOX,
      enabled: true,
    });

    component.submitForm();

    expect(paymentService.createGateway).toHaveBeenCalledWith({
      provider: PaymentProvider.PAYPAL,
      displayName: 'New PayPal Gateway',
      environment: PaymentEnvironment.SANDBOX,
      enabled: true,
    });
    expect(component.gateways()).toEqual([gateway, createdGateway]);
    expect(component.isSaving()).toBe(false);
    expect(component.showForm()).toBe(false);
  });

  it('keeps the form open and shows an error when creating fails', () => {
    paymentService.createGateway.mockReturnValue(
      throwError(() => new Error('request failed')),
    );
    component.openCreateForm();
    component.gatewayForm.controls.displayName.setValue('New PayPal Gateway');

    component.submitForm();

    expect(component.isSaving()).toBe(false);
    expect(component.showForm()).toBe(true);
    expect(component.formError()).toBe(
      'Unable to create payment gateway. Please check the details.',
    );
  });

  it('updates the selected gateway and closes the form on success', () => {
    component.editGateway(gateway);
    component.gatewayForm.controls.displayName.setValue('Updated PayPal Gateway');

    component.submitForm();

    expect(paymentService.updateGateway).toHaveBeenCalledWith(gateway.id, {
      provider: PaymentProvider.PAYPAL,
      displayName: 'Updated PayPal Gateway',
      environment: PaymentEnvironment.SANDBOX,
      enabled: true,
    });
    expect(component.gateways()).toEqual([updatedGateway]);
    expect(component.isSaving()).toBe(false);
    expect(component.showForm()).toBe(false);
  });

  it('keeps the edit form open and shows an error when updating fails', () => {
    paymentService.updateGateway.mockReturnValue(
      throwError(() => new Error('request failed')),
    );
    component.editGateway(gateway);

    component.submitForm();

    expect(component.isSaving()).toBe(false);
    expect(component.showForm()).toBe(true);
    expect(component.formError()).toBe(
      'Unable to update payment gateway. Please try again.',
    );
  });

  it('counts enabled gateways', () => {
    component.gateways.set([
      gateway,
      { ...createdGateway, enabled: false },
    ]);

    expect(component.activeGatewayCount).toBe(1);
  });

  it('does not delete a gateway when confirmation is declined', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);

    component.deleteGateway(gateway);

    expect(paymentService.deleteGateway).not.toHaveBeenCalled();
    expect(component.gateways()).toEqual([gateway]);
  });

  it('removes a gateway after confirmed deletion', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    component.deleteGateway(gateway);

    expect(paymentService.deleteGateway).toHaveBeenCalledWith(gateway.id);
    expect(component.gateways()).toEqual([]);
  });

  it('shows an error when deleting a gateway fails', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    paymentService.deleteGateway.mockReturnValue(
      throwError(() => new Error('request failed')),
    );

    component.deleteGateway(gateway);

    expect(component.loadError()).toBe(
      'Unable to delete payment gateway. Please try again.',
    );
  });
});
