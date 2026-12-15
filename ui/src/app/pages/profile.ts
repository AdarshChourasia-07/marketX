import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api } from '../core/api';
import { AuthService } from '../core/auth.service';
import { KycStatus } from '../core/models';
import { Notify, errorText } from '../core/notify.service';
import { Status } from '../shared/bits';
import { Icon } from '../shared/icon';

@Component({
  selector: 'mx-profile',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, Status, Icon],
  template: `
    <div class="page narrow">
      <div class="page-head"><div><h1>Profile and KYC</h1><p>{{ auth.user()?.email }}, member since {{ auth.user()?.createdAt | date:'MMM y' }}</p></div></div>

      @if (welcome) {
        <p class="welcome">Your account is ready. Verify your PAN below, then add money from the Wallet page to place your first order.</p>
      }

      <section class="panel panel-pad block">
        <div class="block-head"><h2>KYC</h2><mx-status [value]="kyc()?.status ?? 'PENDING'" /></div>
        @switch (kyc()?.status) {
          @case ('VERIFIED') {
            <p class="ok"><mx-icon name="shield" />PAN {{ kyc()?.panMasked }} verified on {{ kyc()?.verifiedAt | date:'d MMM y' }}. You can trade, apply for IPOs and withdraw.</p>
          }
          @case ('SUBMITTED') {
            <p>PAN {{ kyc()?.panMasked }} submitted. Verification usually finishes within a minute. You'll get a notification.</p>
          }
          @default {
            <p class="muted">Enter your PAN as printed on your PAN card, for example ABCDE1234F.</p>
            <form class="inline" [formGroup]="kycForm" (ngSubmit)="submitKyc()">
              <mat-form-field appearance="outline">
                <mat-label>PAN</mat-label>
                <input matInput formControlName="pan" maxlength="10" (input)="upper()" autocomplete="off" />
              </mat-form-field>
              <button mat-flat-button type="submit" [disabled]="busy()">Verify PAN</button>
            </form>
          }
        }
      </section>

      <section class="panel panel-pad block">
        <h2>Personal details</h2>
        <form [formGroup]="profile" (ngSubmit)="saveProfile()">
          <div class="row2">
            <mat-form-field appearance="outline"><mat-label>Full name</mat-label><input matInput formControlName="fullName" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Mobile</mat-label><input matInput formControlName="mobile" maxlength="10" /></mat-form-field>
          </div>
          <button mat-stroked-button type="submit" [disabled]="profile.pristine || busy()">Save details</button>
        </form>
      </section>

      <section class="panel panel-pad block">
        <h2>Password and sessions</h2>
        <form [formGroup]="pw" (ngSubmit)="changePassword()">
          <div class="row2">
            <mat-form-field appearance="outline"><mat-label>Current password</mat-label><input matInput type="password" formControlName="currentPassword" autocomplete="current-password" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>New password</mat-label><input matInput type="password" formControlName="newPassword" autocomplete="new-password" />
              <mat-hint>8+ characters, upper and lower case, a number and a symbol</mat-hint></mat-form-field>
          </div>
          <div class="btns">
            <button mat-stroked-button type="submit" [disabled]="pw.invalid || busy()">Change password</button>
            <button mat-button type="button" (click)="logoutAll()">Log out of all devices</button>
          </div>
        </form>
      </section>
    </div>
  `,
  styles: [`
    .narrow { max-width: 820px; }
    .welcome { padding: 14px 18px; border-radius: 12px; background: var(--mx-gain-soft); color: var(--mx-gain); margin-bottom: 18px; font-weight: 600; }
    .block { margin-bottom: 18px; display: grid; gap: 14px; }
    .block-head { display: flex; align-items: center; gap: 10px; }
    .ok { display: flex; gap: 10px; align-items: center; color: var(--mx-gain); font-weight: 600; }
    .inline { display: flex; gap: 12px; align-items: flex-start; }
    .inline mat-form-field { max-width: 260px; }
    .inline button { height: 54px; }
    .row2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .btns { display: flex; gap: 10px; flex-wrap: wrap; margin-top: 8px; }
    @media (max-width: 640px) { .row2 { grid-template-columns: 1fr; } }
  `],
})
export class Profile implements OnInit {
  protected readonly auth = inject(AuthService);
  private api = inject(Api);
  private notify = inject(Notify);
  private fb = inject(FormBuilder).nonNullable;
  protected readonly welcome = !!inject(ActivatedRoute).snapshot.queryParamMap.get('welcome');
  protected readonly kyc = signal<KycStatus | null>(null);
  protected readonly busy = signal(false);

  protected readonly kycForm = this.fb.group({ pan: ['', [Validators.required, Validators.pattern(/^[A-Z]{5}[0-9]{4}[A-Z]$/)]] });
  protected readonly profile = this.fb.group({
    fullName: [this.auth.user()?.fullName ?? '', Validators.required],
    mobile: [this.auth.user()?.mobile ?? '', [Validators.required, Validators.pattern(/^[6-9]\d{9}$/)]],
  });
  protected readonly pw = this.fb.group({
    currentPassword: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,64}$/)]],
  });

  ngOnInit() { this.loadKyc(); }

  private loadKyc() {
    this.api.kyc().subscribe((k) => {
      this.kyc.set(k);
      // pick up the verification without a reload
      if (k.status === 'SUBMITTED') setTimeout(() => this.loadKyc(), 4000);
      if (k.status === 'VERIFIED' && !this.auth.kycVerified()) this.auth.refresh().subscribe();
    });
  }

  protected upper() { this.kycForm.controls.pan.setValue(this.kycForm.controls.pan.value.toUpperCase()); }

  protected submitKyc() {
    if (this.kycForm.invalid) { this.notify.error(null, 'PAN format is five letters, four digits, one letter, e.g. ABCDE1234F'); return; }
    this.busy.set(true);
    this.api.submitKyc(this.kycForm.getRawValue().pan).subscribe({
      next: (k) => { this.busy.set(false); this.kyc.set(k); setTimeout(() => this.loadKyc(), 4000); },
      error: (e) => { this.busy.set(false); this.notify.error(e); },
    });
  }

  protected saveProfile() {
    this.busy.set(true);
    this.api.updateMe(this.profile.getRawValue()).subscribe({
      next: (u) => { this.busy.set(false); this.auth.updateUser(u); this.profile.markAsPristine(); this.notify.ok('Details saved'); },
      error: (e) => { this.busy.set(false); this.notify.error(e); },
    });
  }

  protected changePassword() {
    this.busy.set(true);
    this.api.changePassword(this.pw.getRawValue()).subscribe({
      next: () => { this.busy.set(false); this.pw.reset(); this.notify.ok('Password changed. Other devices have been logged out.'); },
      error: (e) => { this.busy.set(false); this.notify.error(e, errorText(e)); },
    });
  }

  protected logoutAll() {
    this.api.logoutAll().subscribe(() => { this.notify.ok('Logged out of all devices'); this.auth.logout(); });
  }
}
