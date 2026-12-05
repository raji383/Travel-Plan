export interface CreateAccommodationRequest {
  name: string;
  address?: string;
  checkIn?: string;  // LocalDate: YYYY-MM-DD
  checkOut?: string; // LocalDate: YYYY-MM-DD
  price: number;
}
export interface AccommodationResponse {
  id: string;
  name: string;
  address: string | null;
  checkIn: string | null;  // LocalDate: YYYY-MM-DD
  checkOut: string | null; // LocalDate: YYYY-MM-DD
  price: number;
}
