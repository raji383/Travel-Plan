
export enum PaymentProvider {
  STRIPE = 'STRIPE',
  PAYPAL = 'PAYPAL'
}

export enum PaymentEnvironment {
  SANDBOX = 'SANDBOX',
  PRODUCTION = 'PRODUCTION'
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
