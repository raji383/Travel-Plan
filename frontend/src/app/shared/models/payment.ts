
export enum PaymentProvider {
  CARD = 'CARD',
  PAYPAL = 'PAYPAL'
}

export enum PaymentEnvironment {
  SANDBOX = 'SANDBOX',
  PRODUCTION = 'PRODUCTION'
}

export enum CheckoutPaymentMethod {
  PAYPAL = 'PAYPAL',
  CARD = 'CARD',
}

export type CheckoutPaymentStatus =
  | 'CREATED'
  | 'PROCESSING'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'CANCELLED'
  | 'REFUND_PENDING'
  | 'REFUNDED'
  | 'REFUND_FAILED';

export interface CreateCheckoutPaymentRequest {
  subscriptionId: string;
  method: CheckoutPaymentMethod;
  provider: PaymentProvider.PAYPAL;
}

export interface PaymentStats {
  preferredPaymentMethod: CheckoutPaymentMethod | null;
}

export interface CheckoutPayment {
  id: string;
  subscriptionId: string;
  provider: PaymentProvider;
  method: CheckoutPaymentMethod;
  status: CheckoutPaymentStatus;
  amount: number;
  currency: string;
  providerOrderId: string | null;
  failureReason: string | null;
  createdAt: string;
  completedAt: string | null;
  approveUrl: string | null;
}

export interface PaymentGateway {
  id: string;
  provider: PaymentProvider;
  displayName: string;
  environment: PaymentEnvironment;
  enabled: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface CreatePaymentGatewayRequest {
  provider: PaymentProvider;
  displayName: string;
  environment: PaymentEnvironment;
  enabled?: boolean;
}

export interface UpdatePaymentGatewayRequest {
  provider: PaymentProvider;
  displayName: string;
  environment: PaymentEnvironment;
  enabled: boolean;
}
