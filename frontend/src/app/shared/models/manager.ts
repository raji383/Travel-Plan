export interface PublicManagerProfile {
  id: string;
  firstName: string;
  lastName: string | null;
}

export interface ManagerStats {
  publishedTravels: number;
  completedTravels: number;
  travelersServed: number;
  organizedTravels: number;
  cancelledTravels: number;
}

export interface ManagerEarningRecord {
  id: string;
  travelId: string;
  grossAmount: number;
  commission: number;
  netAmount: number;
  currency: string;
  status: 'PENDING' | 'PROCESSING' | 'PAID' | 'REVERSED';
  createdAt: string;
}

export interface ManagerPayoutRecord {
  id: string;
  amount: number;
  currency: string;
  status: 'SENDING' | 'PROCESSING' | 'PAID' | 'FAILED';
  createdAt: string;
  paidAt: string | null;
}

export interface ManagerEarningsResponse {
  pending: Record<string, number>;
  available: Record<string, number>;
  processing: Record<string, number>;
  paid: Record<string, number>;
  earnings: ManagerEarningRecord[];
  payouts: ManagerPayoutRecord[];
}

export interface ManagerRating {
  rating: number;
  comment: string | null;
  travelTitle: string;
  date: string;
}

export interface ManagerRatingsResponse {
  average: number | null;
  count: number;
  ratings: ManagerRating[];
  page: number;
  size: number;
  totalPages: number;
}
