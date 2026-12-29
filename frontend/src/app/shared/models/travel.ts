import { DestinationResponse } from './destination';
import { MediaResponse } from './media';
import { TransportationResponse, TransportType } from './transportation';

export interface ChangeTravelStatusRequest {
  status: TravelStatus;
}

export enum TravelStatus {
  DRAFT = 'DRAFT',
  PUBLISHED = 'PUBLISHED',
  ARCHIVED = 'ARCHIVED',
  CANCELLED = 'CANCELLED',
}
export interface CreateTravelRequest {
  title: string;
  description: string;
  startDate: string; // LocalDate: YYYY-MM-DD
  endDate: string; // LocalDate: YYYY-MM-DD
  basePrice: number;
  discountPercent: number;
}

export interface UpdateTravelRequest {
  title: string;
  description: string;
  startDate: string; // LocalDate: YYYY-MM-DD
  endDate: string; // LocalDate: YYYY-MM-DD
  basePrice: number;
}

export interface UpdateDiscountRequest {
  discountPercent: number;
}

export interface DiscountResponse {
  basePrice: number;
  discountPercent: number;
  finalPrice: number;
}

export interface TravelDetailResponse {
  id: string;
  title: string;
  description: string;
  startDate: string; // LocalDate: YYYY-MM-DD
  endDate: string; // LocalDate: YYYY-MM-DD
  durationInDays: number;
  basePrice: number;
  discountPercent: number;
  finalPrice: number;
  currency: string;
  status: TravelStatus;
  createdBy: string;
  images: MediaResponse[];
  destinations: DestinationResponse[];
  transportations: TransportationResponse[];
  createdAt: string; // Instant: ISO 8601
  updatedAt: string; // Instant: ISO 8601
}
export interface TravelResponse {
  id: string;
  title: string;
  description: string;
  startDate: string; // LocalDate: YYYY-MM-DD
  endDate: string; // LocalDate: YYYY-MM-DD
  durationInDays: number;
  basePrice: number;
  discountPercent: number;
  finalPrice: number;
  currency: string;
  status: TravelStatus;
  createdAt: string; // Instant: ISO 8601
  updatedAt: string; // Instant: ISO 8601
}

export interface TravelSummaryDto {
  id: string;
  title: string;
  startDate: string; // LocalDate: YYYY-MM-DD
  endDate: string; // LocalDate: YYYY-MM-DD
  basePrice: number;
  discountPercent: number;
  status: TravelStatus;
  destinationCount: number;
  mediaUrl: string | null;
}

export interface AdminTravelRanking {
  travelId: string;
  title: string;
  status: TravelStatus;
  confirmedSubscribers: number;
  capacity: number;
  occupancyRate: number;
  rankingScore: number;
}

export interface TravelSuggestionDto {
  id: string;
  title: string;
  type: 'TRAVEL' | 'DESTINATION';
}

export interface travelSearchParams {
  q?: string;
  status?: TravelStatus;
  startDate?: string;
  endDate?: string;
  transportType?: TransportType;
  minPrice?: number;
  maxPrice?: number;
  sort?: 'date' | 'price-asc' | 'price-desc';
  page?: number;
  size?: number;
}
