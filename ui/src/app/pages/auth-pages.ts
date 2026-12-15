import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { AuthService } from '../core/auth.service';
import { errorText } from '../core/notify.service';
import { Icon } from '../shared/icon';

const AUTH_STYLES = `
  :host { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); min-height: 100vh; }
  .form-side { display: flex; flex-direction: column; padding: 28px clamp(20px, 6vw, 80px); }
  .brand { display: flex; align-items: center; gap: 10px; font-weight: 800; font-size: 19px; color: var(--mx-ink); text-decoration: none; }
  .mark { width: 30px; height: 30px; border-radius: 9px; background: var(--mx-indigo); color: #fff; display: grid; place-items: center;
    box-shadow: inset 0 -3px 0 var(--mx-marigold); }
  html.dark .mark { color: #0d1221; }
  .form { width: 100%; max-width: 400px; margin: auto 0; padding: 40px 0; }
  .form h1 { margin-bottom: 6px; }
  .form > p { color: var(--mx-muted); margin-bottom: 26px; }
  .row2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
  .submit { width: 100%; height: 46px; font-weight: 700; margin-top: 6px; }
  .alt { margin-top: 18px; color: var(--mx-muted); font-size: 14px; }
  .error { background: var(--mx-loss-soft); color: var(--mx-loss); border-radius: 10px; padding: 10px 12px; font-size: 14px; margin-bottom: 16px; }
  .info { background: var(--mx-indigo-soft); color: var(--mx-indigo-ink); border-radius: 10px; padding: 10px 12px; font-size: 14px; margin-bottom: 16px; }
  .side { background: var(--mx-indigo); color: #fff; padding: clamp(28px, 6vw, 72px); display: flex; flex-direction: column; justify-content: center; gap: 18px; }
  html.dark .side { background: #18204a; }
  .side h2 { font-size: 24px; color: #fff; }
  .side p { color: rgba(255,255,255,.78); max-width: 44ch; }
  .accounts { display: grid; gap: 8px; margin-top: 8px; }
  .acct { display: flex; align-items: center; justify-content: space-between; gap: 12px; background: rgba(255,255,255,.08);
    border: 1px solid rgba(255,255,255,.14); border-radius: 12px; padding: 10px 14px; color: #fff; }
  .acct small { display: block; color: rgba(255,255,255,.66); }
  .acct button { border: 0; border-radius: 8px; padding: 7px 12px; font: inherit; font-weight: 700; font-size: 13px; cursor: pointer;
    background: var(--mx-marigold); color: #1b1300; }
  .points { margin: 0; padding: 0; list-style: none; display: grid; gap: 12px; }
  .points li { display: flex; gap: 10px; color: rgba(255,255,255,.86); }
  .points mx-icon { color: var(--mx-marigold); }
  @media (max-width: 900px) { :host { grid-template-columns: 1fr; } .side { order: 2; } }
`;

@Component({
  selector: 'mx-login',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule, Icon],
    template: `
    <div class="form-side">
      <a class="brand" routerLink="/"><span class="mark">X</span>MarketX</a>
      <form class="form" [formGroup]="form" (ngSubmit)="submit()">
        <h1>Log in</h1>
        <p>Welcome back. Prices have been moving while you were away.</p>
        @if (expired) { <div class="info">Your session ended. Log in again to continue.</div> }
        @if (error()) { <div class="error" role="alert">{{ error() }}</div> }
        <mat-form-field appearance="outline">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" autocomplete="email" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Password</mat-label>
          <input matInput type="password" formControlName="password" autocomplete="current-password" />
        </mat-form-field>
        <button mat-flat-button class="submit" type="submit" [disabled]="busy()">{{ busy() ? 'Logging in' : 'Log in' }}</button>
        <p class="alt">New to MarketX? <a routerLink="/signup">Open an account</a></p>
      </form>
    </div>
            <aside class="side">
      <h2>Everything in one account</h2>
      <ul class="points">
        <li><mx-icon name="pulse" />Live prices on every stock, updated each second.</li>
        <li><mx-icon name="wallet" />Every charge shown before you place an order.</li>
        <li><mx-icon name="ipo" />Apply for IPOs in a few taps and track allotment.</li>
        <li><mx-icon name="file" />Contract notes and statements, ready to download.</li>
      </ul>
    </aside>
  `,
  styles: [AUTH_STYLES],
})
export class Login {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly expired = !!this.route.snapshot.queryParamMap.get('expired');
  protected readonly demo = [
    { label: 'Demo investor (with holdings)', email: 'demo1@marketx.dev', password: 'Demo@1234' },
    { label: 'Demo investor', email: 'demo3@marketx.dev', password: 'Demo@1234' },
    { label: 'Exchange admin', email: 'admin@marketx.dev', password: 'Admin@1234' },
  ];

  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  constructor() {
    if (this.route.snapshot.queryParamMap.get('demo')) this.form.setValue({ email: 'demo1@marketx.dev', password: 'Demo@1234' });
  }

  protected fill(email: string, password: string) { this.form.setValue({ email, password }); }

  protected submit() {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.busy.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => {
        const next = this.route.snapshot.queryParamMap.get('next');
        this.router.navigateByUrl(next && next.startsWith('/') ? next : this.auth.isAdmin() ? '/admin' : '/app');
      },
      error: (e) => { this.error.set(errorText(e, 'Could not log in.')); this.busy.set(false); },
    });
  }
}

@Component({
  selector: 'mx-signup',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule, Icon],
  template: `
    <div class="form-side">
      <a class="brand" routerLink="/"><span class="mark">X</span>MarketX</a>
      <form class="form" [formGroup]="form" (ngSubmit)="submit()">
        <h1>Open an account</h1>
        <p>Takes a minute. You'll add money and verify your PAN after this.</p>
        @if (error()) { <div class="error" role="alert">{{ error() }}</div> }
        <mat-form-field appearance="outline">
          <mat-label>Full name</mat-label>
          <input matInput formControlName="fullName" autocomplete="name" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" autocomplete="email" />
        </mat-form-field>
        <div class="row2">
          <mat-form-field appearance="outline">
            <mat-label>Mobile</mat-label>
            <input matInput formControlName="mobile" inputmode="numeric" maxlength="10" autocomplete="tel-national" />
            <mat-hint>10 digits</mat-hint>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Date of birth</mat-label>
            <input matInput type="date" formControlName="dateOfBirth" />
            <mat-hint>18 or older</mat-hint>
          </mat-form-field>
        </div>
         <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Password</mat-label>
          <input matInput type="password" formControlName="password" autocomplete="new-password" />
          <mat-hint>At least 8 characters, with upper and lower case letters, a number and a symbol</mat-hint>
          <mat-error>Use at least 8 characters, with upper and lower case letters, a number and a symbol (for example &#64; or #)</mat-error>
        </mat-form-field>
        <button mat-flat-button class="submit" type="submit" [disabled]="busy()">{{ busy() ? 'Creating account' : 'Create account' }}</button>
        <p class="alt">Already have an account? <a routerLink="/login">Log in</a></p>
      </form>
    </div>
    <aside class="side">
      <h2>What you get</h2>
      <ul class="points">
        <li><mx-icon name="pulse" />Thirty listed companies with prices that move every second.</li>
        <li><mx-icon name="wallet" />A wallet with a full statement of every rupee in and out.</li>
        <li><mx-icon name="ipo" />IPOs with real bidding, lottery allotment and listing day.</li>
        <li><mx-icon name="file" />Daily contract notes for your trades.</li>
      </ul>
    </aside>
  `,
  styles: [AUTH_STYLES],
})
export class Signup {
  private auth = inject(AuthService);
  private router = inject(Router);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    fullName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    mobile: ['', [Validators.required, Validators.pattern(/^[6-9]\d{9}$/)]],
    dateOfBirth: ['', Validators.required],
    password: ['', [Validators.required, Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,64}$/)]],
  });

  protected submit() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.error.set('Check the highlighted fields.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const body = this.form.getRawValue();
    this.auth.signup(body).subscribe({
      next: () => this.auth.login(body.email, body.password).subscribe({
        next: () => this.router.navigate(['/app/profile'], { queryParams: { welcome: 1 } }),
        error: () => this.router.navigate(['/login']),
      }),
      error: (e) => { this.error.set(errorText(e, 'Could not create the account.')); this.busy.set(false); },
    });
  }
}
