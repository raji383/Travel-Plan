export interface ErrorMessage {
  status?: string;
  message: string;
  details?: string | string[] | Record<string, string>;
}
