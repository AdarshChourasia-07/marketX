import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = (_r, state) => {
  const auth = inject(AuthService);
  return auth.loggedIn() ? true : inject(Router).createUrlTree(['/login'], { queryParams: { next: state.url } });
};

export const investorGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  if (!auth.loggedIn()) return inject(Router).createUrlTree(['/login']);
  return auth.isInvestor() ? true : inject(Router).createUrlTree(['/admin']);
};

export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  if (!auth.loggedIn()) return inject(Router).createUrlTree(['/login']);
  return auth.isAdmin() ? true : inject(Router).createUrlTree(['/app']);
};

/** Logged-in users skip the landing, login and signup pages. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  if (!auth.loggedIn()) return true;
  return inject(Router).createUrlTree([auth.isAdmin() ? '/admin' : '/app']);
};
