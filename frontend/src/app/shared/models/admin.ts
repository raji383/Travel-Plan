export interface User {
    id: string | number;
    username: string;
    email: string;
    role: string;
}

export interface CreateUserRequest {
    username: string;
    email: string;
    password: string;
    confirmPassword: string;
    lastName: string;
    phone: string;
    role: 'ADMIN' | 'USER';
}