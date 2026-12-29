import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { UserRole } from '../../models/admin';
import { Users } from './users';

describe('Users', () => {
  let component: Users;
  let fixture: ComponentFixture<Users>;
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Users],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    httpTesting = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Users);
    component = fixture.componentInstance;
    fixture.detectChanges();
    httpTesting.expectOne('http://localhost:8081/api/users').flush([]);
  });

  afterEach(() => httpTesting.verify());

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('creates a user and adds the response to the list', () => {
    component.createUser();
    component.createUserForm.setValue({
      username: 'jordan',
      email: 'jordan@example.com',
      password: 'TravelPass1',
      confirmPassword: 'TravelPass1',
      lastName: 'Jordan',
      phone: '5550100',
      role: UserRole.TRAVELER,
    });

    component.submitCreateUser();

    const request = httpTesting.expectOne('http://localhost:8081/api/users');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      username: 'jordan',
      email: 'jordan@example.com',
      password: 'TravelPass1',
      confirmPassword: 'TravelPass1',
      lastName: 'Jordan',
      phone: '5550100',
      role: UserRole.TRAVELER,
    });
    request.flush({
      id: 'user-id',
      username: 'jordan',
      email: 'jordan@example.com',
      role: UserRole.TRAVELER,
    });

    expect(component.users()).toHaveLength(1);
    expect(component.users()[0].username).toBe('jordan');
    expect(component.showCreateForm()).toBe(false);
  });

  it('does not send a create request when passwords differ', () => {
    component.createUser();
    component.createUserForm.setValue({
      username: 'jordan',
      email: 'jordan@example.com',
      password: 'TravelPass1',
      confirmPassword: 'DifferentPass2',
      lastName: '',
      phone: '',
      role: UserRole.TRAVELER,
    });

    component.submitCreateUser();

    httpTesting.expectNone('http://localhost:8081/api/users', 'passwords must match');
    expect(component.createUserForm.hasError('passwordsDoNotMatch')).toBe(true);
  });

  it('covers missing users, invalid submissions, cancellation and API errors', () => {
    component.editUser('missing-user');
    expect(component.loadError()).toContain('Unable to find');

    component.submitCreateUser();
    expect(component.createUserForm.invalid).toBe(true);

    component.isCreating.set(true);
    component.closeCreateForm();
    expect(component.showCreateForm()).toBe(false);
    component.isCreating.set(false);

    component.createUser();
    component.createUserForm.setValue({
      username: 'jordan', email: 'jordan@example.com', password: 'TravelPass1',
      confirmPassword: 'TravelPass1', lastName: '', phone: '', role: UserRole.TRAVELER,
    });
    component.submitCreateUser();
    const createRequest = httpTesting.expectOne('http://localhost:8081/api/users');
    createRequest.flush({ message: 'failed' }, { status: 500, statusText: 'Server Error' });
    expect(component.createError()).toContain('Unable to create user');

    component.users.set([{ id: 'user-1', username: 'old', email: 'old@example.com', role: UserRole.TRAVELER }]);
    component.editUser('user-1');
    component.submitCreateUser();
    const updateRequest = httpTesting.expectOne('http://localhost:8081/api/users/user-1');
    updateRequest.flush({ message: 'failed' }, { status: 500, statusText: 'Server Error' });
    expect(component.createError()).toContain('Unable to update user');
  });

  it('updates a user and keeps the existing password when no new password is entered', () => {
    const existingUser = {
      id: 'user-id',
      username: 'jordan',
      email: 'jordan@example.com',
      role: UserRole.TRAVELER,
      lastName: 'Jordan',
      phone: '5550100',
    };
    component.users.set([existingUser]);

    component.editUser(existingUser.id);

    expect(component.showCreateForm()).toBe(true);
    expect(component.editingUserId()).toBe(existingUser.id);
    expect(component.createUserForm.controls.password.hasError('required')).toBe(false);

    component.createUserForm.patchValue({
      username: 'jordan-new',
      email: 'jordan-new@example.com',
      lastName: 'New',
    });
    component.submitCreateUser();

    const request = httpTesting.expectOne('http://localhost:8081/api/users/user-id');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      username: 'jordan-new',
      email: 'jordan-new@example.com',
      lastName: 'New',
      phone: '5550100',
      role: 'TRAVELER',
    });
    request.flush({
      ...existingUser,
      username: 'jordan-new',
      email: 'jordan-new@example.com',
      lastName: 'New',
    });

    expect(component.users()).toEqual([
      {
        ...existingUser,
        username: 'jordan-new',
        email: 'jordan-new@example.com',
        lastName: 'New',
      },
    ]);
    expect(component.showCreateForm()).toBe(false);
  });
});
