export interface AdminTransactionSummary {
  id: string;
  travelId: string;
  amount: number;
  currency: string;
  status: string;
  createdAt: string;
  completedAt: string | null;
  refundedAt: string | null;
}

export interface AdminEarningSummary {
  id: string;
  managerId: string;
  travelId: string;
  grossAmount: number;
  commission: number;
  netAmount: number;
  currency: string;
  status: string;
  createdAt: string;
}

export interface AdminPayoutSummary {
  id: string;
  managerId: string;
  amount: number;
  currency: string;
  status: string;
  createdAt: string;
  paidAt: string | null;
}

export interface AdminPaymentOverview {
  transactions: AdminTransactionSummary[];
  earnings: AdminEarningSummary[];
  payouts: AdminPayoutSummary[];
}
