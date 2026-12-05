export interface CreateActivityRequest {
  name: string;
  description?: string;
  activityDate?: string; // LocalDate: YYYY-MM-DD
  price: number;
  optional: boolean;
}



export interface ActivityResponse {
  id: string;
  name: string;
  description: string | null;
  activityDate: string | null; // LocalDate: YYYY-MM-DD
  price: number;
  optional: boolean;
}
