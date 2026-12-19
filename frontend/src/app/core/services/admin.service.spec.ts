import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { CreateUserRequest, UpdateUserRequest, User, UserRole } from '../../shared/models/admin';
import { AdminService } from './admin.service';

describe('AdminService', () => {
  let service: AdminService;
  let httpTestingController: HttpTestingController;

  const user: User = {
    id: 'user-id',
    username: 'jordan',
    email: 'jordan@example.com',
    role: UserRole.TRAVELER,
    lastName: 'Jordan',
    phone: '5550100',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AdminService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('gets all users', () => {
    let response: User[] | undefined;
    service.getAllUsers().subscribe((users) => (response = users));

    const request = httpTestingController.expectOne(`${environment.apiUrl}/api/users`);
    expect(request.request.method).toBe('GET');
    request.flush([user]);

    expect(response).toEqual([user]);
  });

  it('creates a user', () => {
    const newUser: CreateUserRequest = {
      username: 'jordan',
      email: 'jordan@example.com',
      password: 'TravelPass1',
      confirmPassword: 'TravelPass1',
      lastName: 'Jordan',
      phone: '5550100',
      role: UserRole.TRAVELER,
    };
    let response: User | undefined;
    service.createUser(newUser).subscribe((createdUser) => (response = createdUser));

    const request = httpTestingController.expectOne(`${environment.apiUrl}/api/users`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(newUser);
    request.flush(user);

    expect(response).toEqual(user);
  });

  it('updates a user', () => {
    const update: UpdateUserRequest = {
      username: 'jordan-updated',
      email: 'updated@example.com',
      lastName: 'Updated',
      phone: '5550123',
      role: UserRole.ADMIN,
    };
    let response: User | undefined;
    service.updateUser(user.id, update).subscribe((updatedUser) => (response = updatedUser));

    const request = httpTestingController.expectOne(`${environment.apiUrl}/api/users/${user.id}`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(update);
    request.flush({ ...user, ...update });

    expect(response).toEqual({ ...user, ...update });
  });

  it('deletes a user', () => {
    service.deleteUser(user.id).subscribe();

    const request = httpTestingController.expectOne(`${environment.apiUrl}/api/users/${user.id}`);
    expect(request.request.method).toBe('DELETE');
    request.flush(null, { status: 204, statusText: 'No Content' });
  });
});