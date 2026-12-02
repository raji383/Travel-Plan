import { HttpClient } from "@angular/common/http";
import { Injectable } from "@angular/core";
import { Observable } from "rxjs";
import { CreateUserRequest, UpdateUserRequest, User } from "../../shared/models/admin";
import { environment } from "../../../environments/environment";

@Injectable({
    providedIn: 'root'
})
export class AdminService {
    constructor(private http: HttpClient) { }

    getAllUsers(): Observable<User[]> {
        return this.http.get<User[]>(`${environment.apiUrl}/api/users`);
    }

    getallUsers(): Observable<User[]> {
        return this.getAllUsers();
    }

    createUser(request: CreateUserRequest): Observable<User> {
        return this.http.post<User>(`${environment.apiUrl}/api/users`, request);
    }

    updateUser(userId: string | number, request: UpdateUserRequest): Observable<User> {
        return this.http.put<User>(`${environment.apiUrl}/api/users/${userId}`, request);
    }

    deleteUser(userId: string | number): Observable<void> {
        return this.http.delete<void>(`${environment.apiUrl}/api/users/${userId}`);
    }
}