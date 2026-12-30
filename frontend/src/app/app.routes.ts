import { Routes } from '@angular/router';
import { Auth } from './features/auth/auth';
import { guestGuard } from './core/guards/guest-guard';
import { Home } from './features/home/home';
import { authGuard } from './core/guards/auth-guard';
import { Layout } from './features/layout/layout';
import { roleGuard } from './core/guards/role-guard';
import { Dashboard } from './features/dashboard/dashboard';
import { Users } from './shared/components/users/users';
import { DashboardTravels } from './features/dashboard/dashboard-travels';
import { Payment } from './shared/components/payment/payment';
import { TravelDetails } from './shared/components/travel-details/travel-details';
import { Register } from './features/register/register';
import { RoleRequests } from './features/dashboard/role-requests';
import { AdminFeedback } from './shared/components/admin-feedback/admin-feedback';
import { AdminReports } from './shared/components/admin-reports/admin-reports';
import { ManagerDashboard } from './features/manager-dashboard/manager-dashboard';
import { ManagerStatistics } from './features/manager-statistics/manager-statistics';
import { AdminStatistics } from './features/admin-statistics/admin-statistics';
import { Profile } from './features/profile/profile';
import { CheckoutResult } from './features/payment/checkout-result';
import { MyStats } from './features/my-stats/my-stats';
import { ManagerPublicPage } from './features/manager-public-page/manager-public-page';
import { Recommendations } from './features/recommendations/recommendations';
import { AdminTravelHistory } from './features/admin-travel-history/admin-travel-history';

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
        path: 'my-stats',
        component: MyStats,
      },
      {
        path: 'managers/:id',
        component: ManagerPublicPage,
            },
            {
        path: 'recommendations',
        component: Recommendations,
        canActivate: [roleGuard(['TRAVELER'])],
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

      // Shared dashboard with role-specific sections
      {
        path: 'dashboard',
        component: Dashboard,
        canActivate: [roleGuard(['ADMIN', 'TRAVEL_MANAGER'])],
        children: [
          {
            path: 'admin-stats',
            component: AdminStatistics,
            canActivate: [roleGuard(['ADMIN'])],
          },
          {
            path: 'travel-history',
            component: AdminTravelHistory,
            canActivate: [roleGuard(['ADMIN'])],
          },
          {
            path: 'manager-stats',
            component: ManagerStatistics,
            canActivate: [roleGuard(['TRAVEL_MANAGER'])],
          },
          {
            path: 'manager-feedback',
            component: ManagerDashboard,
            canActivate: [roleGuard(['TRAVEL_MANAGER'])],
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
            component: DashboardTravels,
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
            canActivate: [roleGuard(['ADMIN'])],
          },
          {
            path: 'reports',
            component: AdminReports,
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
