import { Routes } from '@angular/router';
import { adminGuard, guestGuard, investorGuard } from './core/guards';
import { Shell } from './layout/shell';

export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [guestGuard], loadComponent: () => import('./pages/landing').then((m) => m.Landing), title: 'MarketX' },
  { path: 'login', canActivate: [guestGuard], loadComponent: () => import('./pages/auth-pages').then((m) => m.Login), title: 'Log in, MarketX' },
  { path: 'signup', canActivate: [guestGuard], loadComponent: () => import('./pages/auth-pages').then((m) => m.Signup), title: 'Create account, MarketX' },
  {
    path: 'app', component: Shell, canActivate: [investorGuard],
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./pages/dashboard').then((m) => m.Dashboard), title: 'Dashboard, MarketX' },
      { path: 'explore', loadComponent: () => import('./pages/explore').then((m) => m.Explore), title: 'Explore stocks, MarketX' },
      { path: 'stock/:symbol', loadComponent: () => import('./pages/stock').then((m) => m.StockPage), title: 'Stock, MarketX' },
      { path: 'orders', loadComponent: () => import('./pages/orders').then((m) => m.Orders), title: 'Orders, MarketX' },
      { path: 'portfolio', loadComponent: () => import('./pages/portfolio').then((m) => m.Portfolio), title: 'Portfolio, MarketX' },
      { path: 'wallet', loadComponent: () => import('./pages/wallet').then((m) => m.WalletPage), title: 'Wallet, MarketX' },
      { path: 'ipo', loadComponent: () => import('./pages/ipo').then((m) => m.IpoPage), title: 'IPOs, MarketX' },
      { path: 'profile', loadComponent: () => import('./pages/profile').then((m) => m.Profile), title: 'Profile, MarketX' },
      { path: 'notifications', loadComponent: () => import('./pages/notifications').then((m) => m.Notifications), title: 'Notifications, MarketX' },
    ],
  },
  {
    path: 'admin', component: Shell, canActivate: [adminGuard],
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./pages/admin/overview').then((m) => m.AdminOverview), title: 'Admin, MarketX' },
      { path: 'companies', loadComponent: () => import('./pages/admin/companies').then((m) => m.AdminCompanies), title: 'Companies, MarketX admin' },
      { path: 'ipos', loadComponent: () => import('./pages/admin/ipos').then((m) => m.AdminIpos), title: 'IPOs, MarketX admin' },
      { path: 'market', loadComponent: () => import('./pages/admin/market').then((m) => m.AdminMarket), title: 'Market control, MarketX admin' },
      { path: 'users', loadComponent: () => import('./pages/admin/users').then((m) => m.AdminUsers), title: 'Users, MarketX admin' },
      { path: 'reports', loadComponent: () => import('./pages/admin/reports').then((m) => m.AdminReports), title: 'Reports, MarketX admin' },
    ],
  },
  { path: '**', redirectTo: '' },
];
