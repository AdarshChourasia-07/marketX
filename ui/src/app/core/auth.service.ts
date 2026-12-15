import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, finalize, firstValueFrom, map, of, shareReplay, tap } from 'rxjs';
import { TokenResponse, User } from './models';

/**
 * The access token lives only in memory (never localStorage). The refresh token is an HttpOnly cookie
 * the browser sends to /api/v1/auth/refresh, so a page reload can silently restore the session.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);

  readonly token = signal<string | null>(null);
  readonly user = signal<User | null>(null);
  readonly loggedIn = computed(() => this.user() !== null);
  readonly isAdmin = computed(() => this.user()?.roles.includes('ADMIN') ?? false);
  readonly isInvestor = computed(() => this.user()?.roles.includes('INVESTOR') ?? false);
  readonly kycVerified = computed(() => this.user()?.kycStatus === 'VERIFIED');
  readonly firstName = computed(() => this.user()?.fullName.split(' ')[0] ?? '');

  private refreshing$: Observable<string | null> | null = null;

  /** Runs once before the app renders: tries to restore the session from the refresh cookie. */
  init(): Promise<unknown> {
    return firstValueFrom(this.refresh().pipe(catchError(() => of(null))));
  }

  login(email: string, password: string) {
    return this.http.post<TokenResponse>('/api/v1/auth/login', { email, password }).pipe(tap((r) => this.accept(r)));
  }

  signup(body: { fullName: string; email: string; mobile: string; dateOfBirth: string; password: string }) {
    return this.http.post<User>('/api/v1/auth/signup', body);
  }

  /** One refresh at a time; concurrent 401s share it. Emits the new token, or null when the session is over. */
  refresh(): Observable<string | null> {
    if (!this.refreshing$) {
      this.refreshing$ = this.http.post<TokenResponse>('/api/v1/auth/refresh', {}).pipe(
        tap((r) => this.accept(r)),
        map((r) => r.accessToken),
        catchError(() => {
          this.clear();
          return of(null);
        }),
        finalize(() => (this.refreshing$ = null)),
        shareReplay(1),
      );
    }
    return this.refreshing$;
  }

  logout() {
    this.http.post('/api/v1/auth/logout', {}).pipe(catchError(() => of(null))).subscribe();
    this.clear();
    this.router.navigateByUrl('/');
  }

  /** Called when the session cannot be recovered (refresh failed). */
  sessionExpired() {
    this.clear();
    this.router.navigate(['/login'], { queryParams: { expired: 1 } });
  }

  updateUser(u: User) { this.user.set(u); }

  private accept(r: TokenResponse) {
    this.token.set(r.accessToken);
    this.user.set(r.user);
  }

  private clear() {
    this.token.set(null);
    this.user.set(null);
  }
}
