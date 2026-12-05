export interface AuthResponse {
    token: string;
}

export interface LoginRequest {
    username: string;
    password: string;
}

export interface RegisterRequest {
    firstName: String;
    lastName: String;
    email: String;
    password: String;
    confirmPassword: String;
    phone: String;

}
