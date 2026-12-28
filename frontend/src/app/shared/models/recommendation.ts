export interface PopularDestination {
  name: string;
  total: number;
}

export interface PersonalizedRecommendation {
  travelId: string;
  title: string;
  startDate: string;
  endDate: string;
  durationDays: number;
  finalPrice: number;
  currency: string;
  cities: string[];
  countries: string[];
  activities: string[];
  transportTypes: string[];
  score: number;
  reasons: string[];
}

export interface TravelHistoryEntry {
  travelId: string;
  subscriptionId: string;
  title: string;
  subscriptionStatus: string;
  confirmedAt: string | null;
  cancelledAt: string | null;
  startDate: string;
  endDate: string;
  rating: number | null;
  comment: string | null;
}
