import { Component, inject, OnInit, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { CreateUserRequest, UpdateUserRequest, User, UserRole } from '../../models/admin';
import { AdminService } from '../../../core/services/admin.service';

@Component({
  imports: [ReactiveFormsModule],
  selector: 'app-users',
  styleUrl: './users.css',
  templateUrl: './users.html',
})
export class Users implements OnInit {
  readonly users = signal<User[]>([]);
  readonly isLoading = signal(true);
  readonly loadError = signal('');
  readonly showCreateForm = signal(false);
  readonly isCreating = signal(false);
  readonly createError = signal('');
  readonly editingUserId = signal<string | number | null>(null);

  private readonly adminService = inject(AdminService);

  private readonly passwordsMatch: ValidatorFn = (
    control: AbstractControl,
  ): ValidationErrors | null => {
    const password = control.get('password')?.value;
    const confirmPassword = control.get('confirmPassword')?.value;
    return password === confirmPassword ? null : { passwordsDoNotMatch: true };
  };

  readonly createUserForm = new FormGroup(
    {
      username: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(3), Validators.maxLength(30)],
      }),
      email: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.email, Validators.maxLength(254)],
      }),
      password: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(72)],
      }),
      confirmPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
      lastName: new FormControl('', {
        nonNullable: true,
        validators: [Validators.maxLength(80)],
      }),
      phone: new FormControl('', {
        nonNullable: true,
        validators: [Validators.maxLength(32)],
      }),
      role: new FormControl<UserRole>(UserRole.TRAVELER, { nonNullable: true }),
    },
    { validators: this.passwordsMatch },
  );

  ngOnInit(): void {
    this.fetchUsers();
  }

  fetchUsers(): void {
    this.isLoading.set(true);
    this.loadError.set('');
    this.adminService.getAllUsers().subscribe({
      next: (users) => {
        this.users.set(users);
        this.isLoading.set(false);
      },
      error: () => {
        this.users.set([]);
        this.loadError.set('Unable to load users. Please try again.');
        this.isLoading.set(false);
      },
    });
  }
  deleteUser(userId: string | number): void {
    this.adminService.deleteUser(userId).subscribe({
      next: () => {
        this.users.set(this.users().filter((user) => user.id !== userId));
      },
      error: () => {
        // this.loadError.set('Unable to delete user. Please try again.');
      },
    });
  }

  editUser(userId: string | number): void {
    const user = this.users().find((item) => String(item.id) === String(userId));
    if (!user) {
      this.loadError.set('Unable to find that user. Refresh the list and try again.');
      return;
    }

    this.editingUserId.set(user.id);
    this.createError.set('');
    this.setPasswordRequired(false);
    this.createUserForm.reset({
      username: user.username,
      email: user.email,
      password: '',
      confirmPassword: '',
      lastName: user.lastName ?? '',
      phone: user.phone ?? '',
      role:
        user.role === UserRole.ADMIN
          ? UserRole.ADMIN
          : user.role === UserRole.TRAVEL_MANAGER
            ? UserRole.TRAVEL_MANAGER
            : UserRole.TRAVELER,
    });
    this.showCreateForm.set(true);
  }

  createUser(): void {
    this.editingUserId.set(null);
    this.setPasswordRequired(true);
    this.createError.set('');
    this.createUserForm.reset({
      username: '',
      email: '',
      password: '',
      confirmPassword: '',
      lastName: '',
      phone: '',
      role: UserRole.TRAVELER,
    });
    this.showCreateForm.set(true);
  }

  closeCreateForm(): void {
    if (this.isCreating()) {
      return;
    }
    this.showCreateForm.set(false);
    this.editingUserId.set(null);
    this.createError.set('');
  }

  submitCreateUser(): void {
    if (this.isCreating()) {
      return;
    }
    if (this.createUserForm.invalid) {
      this.createUserForm.markAllAsTouched();
      return;
    }

    const values = this.createUserForm.getRawValue();
    const userId = this.editingUserId();
    const saveRequest =
      userId === null
        ? this.adminService.createUser(values)
        : this.adminService.updateUser(userId, this.updateRequest(values));

    this.isCreating.set(true);
    this.createError.set('');
    saveRequest.subscribe({
      next: (user) => {
        if (userId === null) {
          this.users.update((users) => [...users, user]);
        } else {
          this.users.update((users) =>
            users.map((existing) => (existing.id === userId ? user : existing)),
          );
        }
        this.isCreating.set(false);
        this.showCreateForm.set(false);
        this.editingUserId.set(null);
      },
      error: () => {
        this.isCreating.set(false);
        this.createError.set(
          userId === null
            ? 'Unable to create user. Check the details and try again.'
            : 'Unable to update user. Check the details and try again.',
        );
      },
    });
  }

  private setPasswordRequired(required: boolean): void {
    const passwordValidators = [Validators.minLength(8), Validators.maxLength(72)];
    if (required) {
      passwordValidators.push(Validators.required);
      this.createUserForm.controls.confirmPassword.setValidators(Validators.required);
    } else {
      this.createUserForm.controls.confirmPassword.clearValidators();
    }

    this.createUserForm.controls.password.setValidators(passwordValidators);
    this.createUserForm.controls.password.updateValueAndValidity();
    this.createUserForm.controls.confirmPassword.updateValueAndValidity();
  }

  private updateRequest(values: CreateUserRequest): UpdateUserRequest {
    const request: UpdateUserRequest = {
      username: values.username,
      email: values.email,
      lastName: values.lastName,
      phone: values.phone,
      role: values.role,
    };

    if (values.password) {
      request.password = values.password;
      request.confirmPassword = values.confirmPassword;
    }

    return request;
  }
}
