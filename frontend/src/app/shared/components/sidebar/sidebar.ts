import { Component, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

interface MenuItem {
  label: string;
  route: string;
  icon: string;
}

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-sidebar',
  styleUrl: './sidebar.css',
  templateUrl: './sidebar.html',
})
export class Sedbar {
  readonly collapsed = signal(false);

  readonly menuItems: readonly MenuItem[] = [
    // { label: 'Home', route: '/home', icon: 'home' },
    { label: 'Dashboard', route: '/dashboard', icon: 'dashboard' },
  ];

  toggleSidebar(): void {
    this.collapsed.update((collapsed) => !collapsed);
  }
}
