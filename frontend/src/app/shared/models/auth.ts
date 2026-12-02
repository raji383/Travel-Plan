export interface AuthResponse {
    jwtToken: string;
}

export interface LoginRequest {
    email: string;
    password: string;
}