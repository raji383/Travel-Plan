export interface CreateTransportationRequest {
  type: TransportType;
  origin: string;
  destination: string;
  departureTime?: string; // LocalDateTime: YYYY-MM-DDTHH:mm:ss
  arrivalTime?: string; // LocalDateTime: YYYY-MM-DDTHH:mm:ss
  price: number;
}
export enum TransportType {
  FLIGHT = 'FLIGHT',
  TRAIN = 'TRAIN',
  BUS = 'BUS',
  BOAT = 'BOAT',
  CAR = 'CAR',
  OTHER = 'OTHER',
}
export interface TransportationResponse {
  id: string;
  type: TransportType;
  origin: string;
  destination: string;
  departureTime: string | null; // LocalDateTime: YYYY-MM-DDTHH:mm:ss
  arrivalTime: string | null; // LocalDateTime: YYYY-MM-DDTHH:mm:ss
  price: number;
}
