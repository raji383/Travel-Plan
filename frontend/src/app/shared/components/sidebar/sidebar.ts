import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { User } from '../../models/auth';

interface MenuItem {
  label: string;
  route: string;
  icon: string;
  roles?: string[];
}

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-sidebar',
  styleUrl: './sidebar.css',
  templateUrl: './sidebar.html',
})
export class Sidebar {
  readonly collapsed = signal(false);
  readonly userService = inject(AuthService);
  readonly user = signal<User | null>(null);

  constructor() {
    this.userService.getMe().subscribe({
      next: (user: User) => {
        this.user.set(user);
      },
      error: (error) => {
        console.error('Failed to fetch current user:', error);
        this.user.set(null);
      },
    });
  }
  readonly menuItems: readonly MenuItem[] = [
    { label: 'Home', route: '/home', icon: 'home' },
    { label: 'Profile', route: '/profile', icon: 'person' },
    { label: 'My stats', route: '/my-stats', icon: 'query_stats' },
    {
      label: 'Recommendations',
      route: '/recommendations',
      icon: 'auto_awesome',
      roles: ['TRAVELER'],
    },
    {
      label: 'Dashboard',
      route: '/dashboard',
      icon: 'dashboard',
      roles: ['ADMIN', 'TRAVEL_MANAGER'],
    },
  ];

  toggleSidebar(): void {
    this.collapsed.update((collapsed) => !collapsed);
  }
}
