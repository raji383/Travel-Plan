export interface AuthResponse {
  token: string;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
  phone: string;
}

export interface RegisterResponse {
  id: string;
  username: string;
  email: string;
  role: string;
  lastName: string | null;
  phone: string | null;
  enabled: boolean;
}
export interface User {
  id: string;
  username: string;
  email: string;
  role: string;
  lastName: string | null;
  phone: string | null;
  enabled: boolean;
}
