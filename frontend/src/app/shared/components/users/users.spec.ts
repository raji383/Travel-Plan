import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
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
      role: 'USER',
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
      role: 'USER',
    });
    request.flush({
      id: 'user-id',
      username: 'jordan',
      email: 'jordan@example.com',
      role: 'USER',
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
      role: 'USER',
    });

    component.submitCreateUser();

    httpTesting.expectNone('http://localhost:8081/api/users', 'passwords must match');
    expect(component.createUserForm.hasError('passwordsDoNotMatch')).toBe(true);
  });
});
