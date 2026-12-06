import { AccommodationResponse } from "./accommodation";
import { ActivityResponse } from "./activity";

export interface CreateDestinationRequest {
  city: string;
  country: string;
  arrivalDate?: string;   // LocalDate: YYYY-MM-DD
  departureDate?: string; // LocalDate: YYYY-MM-DD
  position?: number | null;
}

export interface DestinationResponse {
  id: string;
  city: string;
  country: string;
  arrivalDate: string | null;   // LocalDate: YYYY-MM-DD
  departureDate: string | null; // LocalDate: YYYY-MM-DD
  position: number;
  activities: ActivityResponse[];
  accommodations: AccommodationResponse[];
}
