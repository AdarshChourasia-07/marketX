import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Api } from '../../core/api';
import { Company } from '../../core/models';
import { Notify, errorText } from '../../core/notify.service';
import { Avatar, Status } from '../../shared/bits';
import { FORMAT } from '../../shared/format';

const SECTORS = ['IT', 'BANKING', 'PHARMA', 'AUTO', 'ENERGY', 'FMCG', 'METALS', 'TELECOM', 'OTHER'];

@Component({
  selector: 'mx-company-dialog',
  imports: [MatDialogModule, ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>{{ data ? 'Edit ' + data.symbol : 'Add a company' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="form">
        @if (!data) {
          <mat-form-field appearance="outline"><mat-label>Symbol</mat-label><input matInput formControlName="symbol" maxlength="10" />
            <mat-hint>3 to 10 capital letters</mat-hint></mat-form-field>
        }
        <mat-form-field appearance="outline"><mat-label>Company name</mat-label><input matInput formControlName="name" /></mat-form-field>
        <mat-form-field appearance="outline"><mat-label>Sector</mat-label>
          <mat-select formControlName="sector">@for (s of sectors; track s) { <mat-option [value]="s">{{ s }}</mat-option> }</mat-select></mat-form-field>
        @if (!data) {
          <div class="row2">
            <mat-form-field appearance="outline"><mat-label>Face value (₹)</mat-label><input matInput type="number" formControlName="faceValue" /></mat-form-field>
            <mat-form-field appearance="outline"><mat-label>Total shares</mat-label><input matInput type="number" formControlName="totalShares" /></mat-form-field>
          </div>
        }
        <mat-form-field appearance="outline"><mat-label>Logo colour</mat-label><input matInput formControlName="logoColor" placeholder="#1E88E5" /></mat-form-field>
        <mat-form-field appearance="outline"><mat-label>Description</mat-label><textarea matInput rows="3" formControlName="description"></textarea></mat-form-field>
      </form>
      @if (error()) { <p class="err">{{ error() }}</p> }
    </mat-dialog-content>
    <div class="dialog-actions"><button class="chip" mat-dialog-close>Cancel</button>
      <button class="chip on" [disabled]="form.invalid || busy()" (click)="save()">{{ data ? 'Save changes' : 'Add company' }}</button></div>`,
  styles: [`.form { display: grid; gap: 4px; padding-top: 6px; } .row2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; } .err { color: var(--mx-loss); }`],
})
export class CompanyDialog {
  protected readonly data = inject<Company | null>(MAT_DIALOG_DATA);
  private ref = inject(MatDialogRef<CompanyDialog>);
  private api = inject(Api);
  protected readonly sectors = SECTORS;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    symbol: [this.data?.symbol ?? '', this.data ? [] : [Validators.required, Validators.pattern(/^[A-Z]{3,10}$/)]],
    name: [this.data?.name ?? '', Validators.required],
    sector: [this.data?.sector ?? 'IT', Validators.required],
    faceValue: [10, Validators.min(1)],
    totalShares: [10000000, Validators.min(1000)],
    logoColor: [this.data?.logoColor ?? '#1E2A78', Validators.pattern(/^#[0-9A-Fa-f]{6}$/)],
    description: [this.data?.description ?? ''],
  });

  protected save() {
    this.busy.set(true);
    const v = this.form.getRawValue();
    const call = this.data
      ? this.api.updateCompany(this.data.symbol, { name: v.name, sector: v.sector, logoColor: v.logoColor, description: v.description })
      : this.api.createCompany(v);
    call.subscribe({ next: (c) => this.ref.close(c), error: (e) => { this.busy.set(false); this.error.set(errorText(e)); } });
  }
}

@Component({
  selector: 'mx-admin-companies',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DecimalPipe, MatDialogModule, Avatar, Status, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>Companies</h1><p>Listed stocks trade on the simulator. Unlisted ones can be taken through an IPO or listed directly.</p></div>
        <button class="chip on" (click)="edit(null)">Add company</button></div>
      <div class="chips filt">
        @for (f of filters; track f.v) { <button class="chip" [class.on]="filter() === f.v" (click)="setFilter(f.v)">{{ f.l }}</button> }
      </div>
      <section class="panel"><div class="table-wrap"><table class="grid">
        <thead><tr><th>Company</th><th>Sector</th><th>Status</th><th class="r">LTP</th><th>Volatility</th><th class="r">Circuit</th><th class="r">Actions</th></tr></thead>
        <tbody>
          @for (c of rows(); track c.symbol) {
            <tr>
              <td><span class="co"><mx-avatar [symbol]="c.symbol" [color]="c.logoColor" [size]="30" /><span><b>{{ c.symbol }}</b><small>{{ c.name }}</small></span></span></td>
              <td>{{ c.sector }}</td>
              <td><mx-status [value]="c.status" />@if (c.haltReason) { <small class="muted"> {{ c.haltReason }}</small> }</td>
              <td class="r">{{ c.ltp != null ? (c.ltp | number:'1.2-2') : '-' }}</td>
              <td>
                @if (c.status !== 'UNLISTED') {
                  <select (change)="settings(c, $any($event.target).value, c.circuitPct)">
                    @for (v of ['LOW', 'MEDIUM', 'HIGH']; track v) { <option [value]="v" [selected]="v === c.volatility">{{ v }}</option> }</select>
                } @else { - }
              </td>
              <td class="r">
                @if (c.status !== 'UNLISTED') {
                  <select (change)="settings(c, c.volatility, +$any($event.target).value)">
                    @for (p of [2, 5, 10, 20]; track p) { <option [value]="'' + p" [selected]="p === +c.circuitPct">{{ p }}%</option> }</select>
                } @else { - }
              </td>
              <td class="r acts">
                <button class="chip" (click)="edit(c)">Edit</button>
                @switch (c.status) {
                  @case ('LISTED') { <button class="chip" (click)="halt(c)">Halt</button> }
                  @case ('HALTED') { <button class="chip" (click)="resume(c)">Resume</button> }
                  @case ('UNLISTED') { <button class="chip" (click)="list(c)">List directly</button> }
                }
              </td>
            </tr>
          } @empty { <tr><td colspan="7" class="empty">No companies match.</td></tr> }
        </tbody></table></div></section>
    </div>`,
  styles: [`
    .filt { margin-bottom: 14px; }
    .co { display: flex; align-items: center; gap: 10px; } .co small { display: block; color: var(--mx-muted); font-size: 12.5px; }
    select { font: inherit; font-size: 13.5px; padding: 4px 6px; border-radius: 8px; border: 1px solid var(--mx-line-strong); background: var(--mx-surface); color: var(--mx-ink); }
    .acts { white-space: nowrap; } .acts .chip { margin-left: 6px; }
  `],
})
export class AdminCompanies implements OnInit {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private notify = inject(Notify);
  protected readonly filters = [{ v: '', l: 'All' }, { v: 'LISTED', l: 'Trading' }, { v: 'HALTED', l: 'Halted' }, { v: 'UNLISTED', l: 'Unlisted' }];
  protected readonly filter = signal('');
  protected readonly rows = signal<Company[]>([]);

  ngOnInit() { this.load(); }
  private load() { this.api.companies(this.filter() || undefined).subscribe((r) => this.rows.set(r)); }
  protected setFilter(v: string) { this.filter.set(v); this.load(); }

  private done(msg: string) { return { next: () => { this.notify.ok(msg); this.load(); }, error: (e: unknown) => this.notify.error(e) }; }

  protected edit(c: Company | null) {
    this.dialog.open(CompanyDialog, { data: c, width: '520px', maxWidth: '94vw' }).afterClosed()
      .subscribe((r) => { if (r) { this.notify.ok(c ? 'Company updated' : `${r.symbol} added as unlisted`); this.load(); } });
  }
  protected settings(c: Company, vol: string, circuit: number) { this.api.companySettings(c.symbol, vol, circuit).subscribe(this.done(`${c.symbol} settings saved`)); }
  protected halt(c: Company) {
    const reason = prompt(`Why halt ${c.symbol}?`, 'Pending announcement');
    if (reason) this.api.halt(c.symbol, reason).subscribe(this.done(`${c.symbol} halted`));
  }
  protected resume(c: Company) { this.api.resume(c.symbol).subscribe(this.done(`${c.symbol} trading again`)); }
  protected list(c: Company) {
    const p = prompt(`Opening price for ${c.symbol} (₹)`, '100');
    if (p && +p >= 1) this.api.listCompany(c.symbol, +p).subscribe(this.done(`${c.symbol} listed at ₹${p}`));
  }
}