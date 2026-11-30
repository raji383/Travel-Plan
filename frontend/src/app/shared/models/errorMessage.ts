export interface ErrorMessage {
  status?: string;
  message: string;
  code: string | number;
  details?: string | string[] | Record<string, unknown>;
}
