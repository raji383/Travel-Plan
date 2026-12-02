import { Routes } from '@angular/router';
import { Auth } from './features/auth/auth';
import { guestGuard } from './core/guards/guest-guard';
import { Home } from './features/home/home';
import { authGuard } from './core/guards/auth-guard';
import { Layout } from './features/layout/layout';
import { roleGuard } from './core/guards/role-guard';
import { Dashboard } from './features/dashboard/dashboard';

export const routes: Routes = [
    { path: 'login', component: Auth, canActivate: [guestGuard] },
    { path: '', redirectTo: 'home', pathMatch: 'full' },
    {
        path: '',
        component: Layout,
        canActivate: [authGuard],
        children: [
            { path: 'home', component: Home, canActivate: [authGuard] },
            { path: 'dashboard', component: Dashboard, canActivate: [roleGuard(['ADMIN'])] },
        ]
    },
    { path: '**', redirectTo: 'login' }
];
