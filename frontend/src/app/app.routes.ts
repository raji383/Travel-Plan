import { Routes } from '@angular/router';
import { Auth } from './features/auth/auth';
import { guestGuard } from './core/guards/guest-guard';
import { Home } from './features/home/home';
import { authGuard } from './core/guards/auth-guard';
import { Layout } from './features/layout/layout';
import { roleGuard } from './core/guards/role-guard';
import { Dashboard } from './features/dashboard/dashboard';
import { Users } from './shared/components/users/users';
import { Travels } from './shared/components/travels/travels';
import { Payment } from './shared/components/payment/payment';
import { TravelDetails } from './shared/components/travel-details/travel-details';
import { PopularDestinations } from './shared/components/popular-destinations/popular-destinations';
import { Register } from './features/register/register';
import { RoleRequests } from './features/dashboard/role-requests';
import { AdminFeedback } from './shared/components/admin-feedback/admin-feedback';
import { ManagerDashboard } from './features/manager-dashboard/manager-dashboard';
import { Profile } from './features/profile/profile';
import { CheckoutResult } from './features/payment/checkout-result';

export const routes: Routes = [
  // Public routes
  {
    path: 'login',
    component: Auth,
    canActivate: [guestGuard],
  },
  {
    path: 'register',
    component: Register,
    canActivate: [guestGuard],
  },

  // Authenticated application
  {
    path: '',
    component: Layout,
    canActivate: [authGuard],
    children: [
      {
        path: 'home',
        component: Home,
      },
      {
        path: 'profile',
        component: Profile,
      },
      {
        path: 'checkout/return',
        component: CheckoutResult,
      },
      {
        path: 'checkout/cancel',
        component: CheckoutResult,
        data: { checkoutCancelled: true },
      },

      // Regular user travel details
      {
        path: 'travels/:travelId',
        component: TravelDetails,
        data: {
          canEdit: false,
          canViewFeedback: false,
          backUrl: '/home',
        },
      },

      // Travel manager dashboard and owned travel reviews
      {
        path: 'manager',
        component: ManagerDashboard,
        canActivate: [roleGuard(['TRAVEL_MANAGER'])],
      },
      {
        path: 'manager/travels/:travelId',
        component: TravelDetails,
        canActivate: [roleGuard(['TRAVEL_MANAGER'])],
        data: {
          canEdit: false,
          canViewFeedback: true,
          backUrl: '/manager',
        },
      },

      // Admin dashboard
      {
        path: 'dashboard',
        component: Dashboard,
        canActivate: [roleGuard(['ADMIN', 'TRAVEL_MANAGER'])],
        children: [
          {
            path: '',
            redirectTo: 'travels',
            pathMatch: 'full',
          },
          {
            path: 'users',
            component: Users,
            canActivate: [roleGuard(['ADMIN'])],
          },
          {
            path: 'role-requests',
            component: RoleRequests,
            canActivate: [roleGuard(['ADMIN'])],
          },
          {
            path: 'travels',
            component: Travels,
          },
          {
            path: 'travels/:travelId',
            component: TravelDetails,
            data: {
              canEdit: true,
              canViewFeedback: true,
              backUrl: '/dashboard/travels',
            },
          },
          {
            path: 'feedback',
            component: AdminFeedback,
          },
          {
            path: 'popular-destinations',
            component: PopularDestinations,
            canActivate: [roleGuard(['ADMIN'])],
          },
          {
            path: 'payment',
            component: Payment,
            canActivate: [roleGuard(['ADMIN'])],
          },
        ],
      },
    ],
  },

  // Default redirects
  {
    path: '',
    redirectTo: 'home',
    pathMatch: 'full',
  },
  {
    path: '**',
    redirectTo: 'home',
  },
];
