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

export const routes: Routes = [
    { path: 'login', component: Auth, canActivate: [guestGuard] },
    { path: 'register', component: Register, canActivate: [guestGuard] },

    { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    {
        path: '',
        component: Layout,
        canActivate: [authGuard],
        children: [
            {
                path: 'travels/:travelId',
                component: TravelDetails,
                canActivate: [authGuard],
                data: { canEdit: false, backUrl: '/dashboard/travels' },
            },
            {
                path: 'dashboard',
                component: Dashboard,
                canActivate: [roleGuard(['ADMIN'])],
                children: [
                    { path: '', redirectTo: 'users', pathMatch: 'full' },
                    { path: 'users', component: Users, canActivate: [authGuard] },
                    { path: 'travels', component: Travels, canActivate: [authGuard] },
                    {
                        path: 'popular-destinations',
                        component: PopularDestinations,
                        canActivate: [authGuard],
                    },
                    {
                        path: 'travels/:travelId',
                        component: TravelDetails,
                        canActivate: [authGuard],
                        data: { canEdit: true, backUrl: '/dashboard/travels' },
                    },
                    { path: 'payment', component: Payment, canActivate: [authGuard] },
                ],
            },
        ]
    },
    { path: '**', redirectTo: 'dashboard' }
];
