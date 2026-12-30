export type SubscriptionStatus =
  | 'PENDING_PAYMENT'
  | 'CONFIRMED'
  | 'CANCELLED'
  | 'EXPIRED';

export interface TravelerStats {
  pastTrips: number;
  cancellations: number;
}

export interface TravelSubscription {
  id: string;
  travelId: string;
  travelTitle: string;
  travelerId: string;
  status: SubscriptionStatus;
  amount: number;
  currency: string;
  expiresAt: string | null;
  createdAt: string;
  confirmedAt: string | null;
  cancelledAt: string | null;
  travelerName?: string | null;
  travelerEmail?: string | null;
  travelStartDate?: string | null;
  travelEndDate?: string | null;
  travelStatus?: string | null;
}

export interface TravelAvailability {
  travelId: string;
  capacity: number;
  taken: number;
  available: number;
}

export interface TravelerParticipation {
  travelId: string;
  travelTitle: string;
  startDate: string;
  endDate: string;
  status: SubscriptionStatus;
  subscribedAt: string;
}

export interface ManagerTravelerProfile {
  username: string;
  lastName: string | null;
  participationHistory: TravelerParticipation[];
}
