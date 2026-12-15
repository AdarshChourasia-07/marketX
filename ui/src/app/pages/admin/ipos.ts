import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Api } from '../../core/api';
import { Company, Ipo, IpoBid } from '../../core/models';
import { Notify, errorText } from '../../core/notify.service';
import { Status } from '../../shared/bits';
import { FORMAT } from '../../shared/format';

function iso(d: Date) { return d.toISOString().slice(0, 10); }
function addDays(n: number) { const d = new Date(); d.setDate(d.getDate() + n); return iso(d); }

@Component({
  selector: 'mx-ipo-create',
  imports: [MatDialogModule, ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Create an IPO</h2>
    <mat-dialog-content>
      @if (!companies().length) { <p class="muted">Add an unlisted company on the Companies page first.</p> }
      <form [formGroup]="form" class="form">
        <mat-form-field appearance="outline"><mat-label>Company (unlisted)</mat-label>
          <mat-select formControlName="symbol">@for (c of companies(); track c.symbol) { <mat-option [value]="c.symbol">{{ c.symbol }}, {{ c.name }}</mat-option> }</mat-select></mat-form-field>
        <div class="row2">
          <mat-form-field appearance="outline"><mat-label>Price band low (₹)</mat-label><input matInput type="number" formControlName="priceBandLow" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Price band high (₹)</mat-label><input matInput type="number" formControlName="priceBandHigh" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Lot size (shares)</mat-label><input matInput type="number" formControlName="lotSize" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Shares offered</mat-label><input matInput type="number" formControlName="sharesOffered" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Max lots per investor</mat-label><input matInput type="number" formControlName="maxLotsRetail" /></mat-form-field>
          <span></span>
          <mat-form-field appearance="outline"><mat-label>Opens</mat-label><input matInput type="date" formControlName="openDate" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Closes</mat-label><input matInput type="date" formControlName="closeDate" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Allotment</mat-label><input matInput type="date" formControlName="allotmentDate" /></mat-form-field>
          <mat-form-field appearance="outline"><mat-label>Listing</mat-label><input matInput type="date" formControlName="listingDate" /></mat-form-field>
        </div>
      </form>
      <p class="muted small">Created as a draft. Publish it to make it visible; it opens for bids on the open date.</p>
      @if (error()) { <p class="err">{{ error() }}</p> }
    </mat-dialog-content>
    <div class="dialog-actions"><button class="chip" mat-dialog-close>Cancel</button>
      <button class="chip on" [disabled]="form.invalid || busy()" (click)="save()">Create IPO</button></div>`,
  styles: [`.form { padding-top: 6px; } .row2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0 12px; } .err { color: var(--mx-loss); }`],
})
export class IpoCreateDialog implements OnInit {
  private api = inject(Api);
  private ref = inject(MatDialogRef<IpoCreateDialog>);
  protected readonly companies = signal<Company[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    symbol: ['', Validators.required],
    priceBandLow: [95, [Validators.required, Validators.min(1)]],
    priceBandHigh: [100, [Validators.required, Validators.min(1)]],
    lotSize: [150, [Validators.required, Validators.min(1)]],
    sharesOffered: [1000000, [Validators.required, Validators.min(1)]],
    maxLotsRetail: [13, [Validators.required, Validators.min(1), Validators.max(100)]],
    openDate: [addDays(0)], closeDate: [addDays(2)], allotmentDate: [addDays(3)], listingDate: [addDays(5)],
  });
  ngOnInit() { this.api.companies('UNLISTED').subscribe((c) => this.companies.set(c)); }
  protected save() {
    this.busy.set(true);
    this.api.createIpo(this.form.getRawValue()).subscribe({
      next: (i) => this.ref.close(i), error: (e) => { this.busy.set(false); this.error.set(errorText(e)); } });
  }
}

@Component({
  selector: 'mx-admin-ipos',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe, MatDialogModule, Status, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>IPOs</h1>
        <p>Lifecycle: upcoming, open, closed, allotted, listed. Dates move it along automatically; the shortcut buttons let you demo the whole flow in minutes.</p></div>
        <button class="chip on" (click)="create()">Create IPO</button></div>

      <div class="layout">
        <section class="panel"><div class="table-wrap"><table class="grid">
          <thead><tr><th>IPO</th><th>Status</th><th>Dates</th><th class="r">Subscribed</th><th class="r">Next step</th></tr></thead>
          <tbody>
            @for (i of ipos(); track i.id) {
              <tr class="link" [class.sel]="sel()?.id === i.id" (click)="select(i)">
                <td><b>{{ i.symbol }}</b><br /><small class="muted">₹{{ i.priceBandLow }} to ₹{{ i.priceBandHigh }}, lot {{ i.lotSize }}</small></td>
                <td><mx-status [value]="i.status" /></td>
                <td class="muted small">{{ i.openDate | date:'d MMM' }} to {{ i.closeDate | date:'d MMM' }}<br />lists {{ i.listingDate | date:'d MMM' }}</td>
                <td class="r">{{ i.subscription.times }}x<br /><small class="muted">{{ i.subscription.applicants }} applicants</small></td>
                <td class="r acts" (click)="$event.stopPropagation()">
                  @switch (i.status) {
                    @case ('DRAFT') { <button class="chip" (click)="act(i, 'publish')">Publish</button> }
                    @case ('UPCOMING') { <button class="chip" (click)="act(i, 'cancel')">Cancel</button> }
                    @case ('OPEN') { <button class="chip" (click)="act(i, 'close-now')">Close now</button> }
                    @case ('CLOSED') { <button class="chip" (click)="act(i, 'allot-now')">Run allotment</button> }
                    @case ('ALLOTTED') { <button class="chip" (click)="listNow(i)">List now</button> }
                  }
                </td>
              </tr>
            } @empty { <tr><td colspan="5" class="empty">No IPOs yet.</td></tr> }
          </tbody></table></div></section>

        <aside class="panel side">
          @if (sel(); as i) {
            <div class="panel-head"><h2>{{ i.companyName }}</h2></div>
            <dl class="kv pad">
              <div><dt>Issue size</dt><dd>{{ i.issueSize | cinr }}</dd></div>
              <div><dt>Lots bid / offered</dt><dd>{{ i.subscription.lotsBid | qty }} / {{ i.subscription.lotsOffered | qty }}</dd></div>
              @if (i.issuePrice) { <div><dt>Issue price</dt><dd>{{ i.issuePrice | inr }}</dd></div> }
              @if (i.listingPrice) { <div><dt>Listing price</dt><dd>{{ i.listingPrice | inr }} ({{ i.listingGainPct | pct }})</dd></div> }
            </dl>
            <h3 class="pad">Bids</h3>
            <table class="grid"><thead><tr><th>User</th><th class="r">Lots</th><th class="r">Price</th><th>Status</th><th class="r">Allotted</th></tr></thead><tbody>
              @for (b of bids(); track b.bidId) {
                <tr><td>#{{ b.userId }}</td><td class="r">{{ b.lots }}</td><td class="r">{{ b.bidPrice | number:'1.2-2' }}</td>
                  <td><mx-status [value]="b.status" /></td><td class="r">{{ b.allotment ? b.allotment.lotsAllotted + ' lots' : '-' }}</td></tr>
              } @empty { <tr><td colspan="5" class="muted">No bids.</td></tr> }
            </tbody></table>
          } @else { <p class="empty">Select an IPO to see its bids.</p> }
        </aside>
      </div>
    </div>`,
  styles: [`
    .layout { display: grid; grid-template-columns: 1.4fr 1fr; gap: 20px; align-items: start; }
    .side { position: sticky; top: 84px; max-height: calc(100vh - 110px); overflow: auto; }
    .pad { padding: 0 20px; } h3 { margin: 16px 0 8px; font-size: 15px; }
    tr.sel { background: var(--mx-indigo-soft); }
    .acts { white-space: nowrap; }
    @media (max-width: 1100px) { .layout { grid-template-columns: 1fr; } .side { position: static; max-height: none; } }
  `],
})
export class AdminIpos implements OnInit {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private notify = inject(Notify);
  protected readonly ipos = signal<Ipo[]>([]);
  protected readonly sel = signal<Ipo | null>(null);
  protected readonly bids = signal<IpoBid[]>([]);

  ngOnInit() { this.load(); }
  private load() {
    this.api.adminIpos().subscribe((l) => {
      this.ipos.set(l);
      const s = this.sel();
      if (s) { const fresh = l.find((x) => x.id === s.id); if (fresh) this.select(fresh); }
    });
  }
  protected select(i: Ipo) { this.sel.set(i); this.api.ipoBids(i.id).subscribe((b) => this.bids.set(b)); }
  protected create() {
    this.dialog.open(IpoCreateDialog, { width: '620px', maxWidth: '94vw' }).afterClosed()
      .subscribe((r) => { if (r) { this.notify.ok('IPO created as a draft'); this.load(); } });
  }
  protected act(i: Ipo, a: 'publish' | 'close-now' | 'allot-now' | 'cancel') {
    if (a === 'cancel' && !confirm(`Cancel the ${i.symbol} IPO? Any bids are refunded.`)) return;
    this.api.ipoAction(i.id, a).subscribe({
      next: () => { this.notify.ok({ publish: 'Published', 'close-now': 'Bidding closed', 'allot-now': 'Allotment done, investors notified', cancel: 'IPO cancelled' }[a]); this.load(); },
      error: (e) => this.notify.error(e),
    });
  }
  protected listNow(i: Ipo) {
    const p = prompt(`Listing price for ${i.symbol}. Leave empty for a simulated price based on demand.`, '');
    if (p === null) return;
    this.api.listIpo(i.id, p ? +p : null).subscribe({
      next: (r) => { this.notify.ok(`${i.symbol} listed at ₹${r.listingPrice}`); this.load(); }, error: (e) => this.notify.error(e) });
  }
}
