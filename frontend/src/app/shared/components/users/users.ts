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
import { CreateUserRequest, User } from '../../models/admin';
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
      role: new FormControl<'USER' | 'ADMIN'>('USER', { nonNullable: true }),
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
    // Implement the logic to edit the user with the given userId
  }

  createUser(): void {
    this.createError.set('');
    this.createUserForm.reset({
      username: '',
      email: '',
      password: '',
      confirmPassword: '',
      lastName: '',
      phone: '',
      role: 'USER',
    });
    this.showCreateForm.set(true);
  }

  closeCreateForm(): void {
    if (this.isCreating()) {
      return;
    }
    this.showCreateForm.set(false);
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

    const request: CreateUserRequest = this.createUserForm.getRawValue();
    this.isCreating.set(true);
    this.createError.set('');
    this.adminService.createUser(request).subscribe({
      next: (user) => {
        this.users.update((users) => [...users, user]);
        this.isCreating.set(false);
        this.showCreateForm.set(false);
      },
      error: () => {
        this.isCreating.set(false);
        this.createError.set('Unable to create user. Check the details and try again.');
      },
    });
  }
}
