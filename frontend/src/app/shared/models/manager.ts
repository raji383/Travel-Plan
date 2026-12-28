export interface PublicManagerProfile {
  id: string;
  firstName: string;
  lastName: string;
}

export interface ManagerStats {
  publishedTravels: number;
  completedTravels: number;
  travelersServed: number;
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
