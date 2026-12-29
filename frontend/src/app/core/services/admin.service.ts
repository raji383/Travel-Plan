import { HttpClient } from "@angular/common/http";
import { Injectable } from "@angular/core";
import { Observable } from "rxjs";
import { CreateUserRequest, UpdateUserRequest, User } from "../../shared/models/admin";
import { environment } from "../../../environments/environment";

export interface RoleChangeRequest {
    id: string;
    travelerId: string;
    firstName: string;
    lastName: string | null;
    email: string;
    status: 'PENDING' | 'APPROVED' | 'REJECTED';
    createdAt: string;
    reviewedAt: string | null;
    travelerExists?: boolean;
}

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

    getRoleChangeRequests(): Observable<RoleChangeRequest[]> {
        return this.http.get<RoleChangeRequest[]>(`${environment.apiUrl}/api/users/role-requests`);
    }

    reviewRoleChangeRequest(id: string, approve: boolean): Observable<RoleChangeRequest> {
        const action = approve ? 'approve' : 'reject';
        return this.http.post<RoleChangeRequest>(`${environment.apiUrl}/api/users/role-requests/${id}/${action}`, {});
    }

    requestTravelManagerRole(): Observable<RoleChangeRequest> {
        return this.http.post<RoleChangeRequest>(`${environment.apiUrl}/api/traveler/role-request`, {});
    }

    getMyRoleChangeRequest(): Observable<RoleChangeRequest | null> {
        return this.http.get<RoleChangeRequest | null>(`${environment.apiUrl}/api/traveler/role-request`);
    }
}
