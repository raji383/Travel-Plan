export interface User {
    id: string | number;
    username: string;
    email: string;
    role: string;
    lastName?: string | null;
    phone?: string | null;
}

export interface CreateUserRequest {
    username: string;
    email: string;
    password: string;
    confirmPassword: string;
    lastName: string;
    phone: string;
    role: UserRole;
}

export interface UpdateUserRequest {
    username: string;
    email: string;
    password?: string;
    confirmPassword?: string;
    lastName: string;
    phone: string;
    role: UserRole;
}

export enum UserRole {
    ADMIN = 'ADMIN',
    TRAVEL_MANAGER = 'TRAVEL_MANAGER',
    TRAVELER = 'TRAVELER'
}