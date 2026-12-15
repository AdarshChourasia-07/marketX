import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { Api } from '../core/api';
import { AuthService } from '../core/auth.service';
import { Ipo, IpoBid } from '../core/models';
import { Notify, errorText } from '../core/notify.service';
import { Avatar, Status } from '../shared/bits';
import { FORMAT } from '../shared/format';
import { Icon } from '../shared/icon';

/** The four dates of an IPO are a real sequence, so they are drawn as a timeline. */
@Component({
  selector: 'mx-ipo-timeline',
  imports: [DatePipe],
  template: `
    <ol class="tl">
      @for (s of steps(); track s.label) {
        <li [class.done]="s.done" [class.now]="s.now"><b>{{ s.label }}</b><span>{{ s.date | date:'d MMM' }}</span></li>
      }
    </ol>`,
  styles: [`
    .tl { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(4, 1fr); }
    li { position: relative; padding-top: 16px; font-size: 12.5px; color: var(--mx-muted); }
    li::before { content: ''; position: absolute; top: 0; left: 0; width: 10px; height: 10px; border-radius: 50%;
      background: var(--mx-surface); border: 2px solid var(--mx-line-strong); z-index: 1; }
    li:not(:last-child)::after { content: ''; position: absolute; top: 5px; left: 10px; right: 0; height: 2px; background: var(--mx-line-strong); }
    li.done::before, li.now::before { background: var(--mx-indigo); border-color: var(--mx-indigo); }
    li.done::after { background: var(--mx-indigo); }
    li.now b { color: var(--mx-indigo-ink); }
    b { display: block; color: var(--mx-ink); font-weight: 650; }
  `],
})
export class IpoTimeline {
  readonly data = input.required<Ipo>();
  protected readonly steps = computed(() => {
    const i = this.data();
    const order = ['OPEN', 'CLOSED', 'ALLOTTED', 'LISTED'];
    const at = order.indexOf(i.status);
    return [
      { label: 'Opens', date: i.openDate }, { label: 'Closes', date: i.closeDate },
      { label: 'Allotment', date: i.allotmentDate }, { label: 'Listing', date: i.listingDate },
    ].map((s, idx) => ({ ...s, done: at > idx, now: at === idx }));
  });
}

@Component({
  selector: 'mx-ipo-apply',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MatDialogModule, Icon, ...FORMAT],
  template: `
    <h2 mat-dialog-title>{{ data.bid ? 'Change your bid' : 'Apply for ' + data.ipo.companyName }}</h2>
    <mat-dialog-content>
      <p class="muted">Price band ₹{{ data.ipo.priceBandLow }} to ₹{{ data.ipo.priceBandHigh }}, {{ data.ipo.lotSize }} shares per lot, up to {{ data.ipo.maxLots }} lots.</p>
      <div class="field">
        <span>Lots</span>
        <div class="step">
          <button (click)="lots.set(max(1, lots() - 1))" aria-label="Fewer lots"><mx-icon name="minus" [size]="18" /></button>
          <b class="num">{{ lots() }}</b>
          <button (click)="lots.set(min(data.ipo.maxLots, lots() + 1))" aria-label="More lots"><mx-icon name="plus" [size]="18" /></button>
        </div>
        <small class="muted">{{ lots() * data.ipo.lotSize | qty }} shares</small>
      </div>
      <label class="cut"><input type="checkbox" [checked]="cutOff()" (change)="cutOff.set($any($event.target).checked)" />
        Bid at cut-off (the final issue price). Recommended.</label>
      @if (!cutOff()) {
        <div class="field">
          <span>Your price</span>
          <input type="number" [min]="data.ipo.priceBandLow" [max]="data.ipo.priceBandHigh" step="0.5" [value]="price()"
                 (input)="price.set(+$any($event.target).value)" />
          <small class="muted">Bids below the issue price are not eligible and are refunded when the IPO closes.</small>
        </div>
      }
      <div class="total"><span>Amount blocked in your wallet</span><b class="num">{{ amount() | inr }}</b></div>
      @if (error()) { <p class="err" role="alert">{{ error() }}</p> }
    </mat-dialog-content>
    <div class="dialog-actions">
      <button class="chip" mat-dialog-close>Cancel</button>
      <button class="chip on" [disabled]="busy()" (click)="submit()">{{ busy() ? 'Submitting' : data.bid ? 'Update bid' : 'Apply' }}</button>
    </div>
  `,
  styles: [`
    .field { display: grid; gap: 6px; margin: 16px 0; }
    .field > span { font-weight: 650; font-size: 14px; }
    .field input[type=number] { height: 42px; border: 1.5px solid var(--mx-line-strong); border-radius: 10px; padding: 0 12px; font: inherit;
      font-weight: 700; background: var(--mx-surface); color: var(--mx-ink); width: 160px; }
    .step { display: inline-flex; align-items: center; gap: 16px; }
    .step button { width: 38px; height: 38px; border-radius: 10px; border: 1.5px solid var(--mx-line-strong); background: var(--mx-surface);
      color: var(--mx-ink); cursor: pointer; display: grid; place-items: center; }
    .step b { font-size: 22px; min-width: 32px; text-align: center; }
    .cut { display: flex; gap: 8px; align-items: center; font-size: 14px; }
    .total { display: flex; justify-content: space-between; padding: 14px 0 4px; border-top: 1px solid var(--mx-line); margin-top: 12px; }
    .total b { font-size: 18px; }
    .err { color: var(--mx-loss); margin-top: 8px; }
  `],
})
export class IpoApplyDialog {
  protected readonly data = inject<{ ipo: Ipo; bid: IpoBid | null }>(MAT_DIALOG_DATA);
  private ref = inject(MatDialogRef<IpoApplyDialog>);
  private api = inject(Api);
  protected readonly lots = signal(this.data.bid?.lots ?? 1);
  protected readonly cutOff = signal(this.data.bid?.cutOff ?? true);
  protected readonly price = signal(this.data.bid?.bidPrice ?? this.data.ipo.priceBandHigh);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly amount = computed(() =>
    this.lots() * this.data.ipo.lotSize * (this.cutOff() ? this.data.ipo.priceBandHigh : this.price()));
  protected readonly max = Math.max;
  protected readonly min = Math.min;

  protected submit() {
    this.busy.set(true);
    this.error.set(null);
    const body = { lots: this.lots(), bidPrice: this.cutOff() ? this.data.ipo.priceBandHigh : this.price(), cutOff: this.cutOff() };
    const call = this.data.bid ? this.api.modifyBid(this.data.ipo.id, body) : this.api.bid(this.data.ipo.id, body);
    call.subscribe({
      next: (b) => this.ref.close(b),
      error: (e) => { this.busy.set(false); this.error.set(errorText(e)); },
    });
  }
}

@Component({
  selector: 'mx-ipo-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe, RouterLink, MatDialogModule, Avatar, Status, IpoTimeline, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>IPOs</h1><p>Apply while an IPO is open. Money is blocked, not debited, until allotment.</p></div>
        <div class="seg">
          @for (t of tabs; track t.key) { <button [class.on]="tab() === t.key" (click)="tab.set(t.key)">{{ t.label }}</button> }
        </div>
      </div>

      @if (!auth.kycVerified()) {
        <p class="note">Verify your PAN on the <a routerLink="/app/profile">profile page</a> to apply for IPOs.</p>
      }

      @if (tab() !== 'mine') {
        <div class="list">
          @for (i of shown(); track i.id) {
            <article class="panel ipo">
              <div class="top">
                <mx-avatar [symbol]="i.symbol" [size]="46" />
                <div class="name">
                  <h2>{{ i.companyName }}</h2>
                  <span class="muted small">{{ i.symbol }}, {{ i.sector }}</span>
                </div>
                <mx-status [value]="i.status" />
              </div>
              @if (i.description) { <p class="desc">{{ i.description }}</p> }
              <dl class="kv facts">
                <div><dt>Price band</dt><dd>₹{{ i.priceBandLow }} to ₹{{ i.priceBandHigh }}</dd></div>
                <div><dt>Lot size</dt><dd>{{ i.lotSize }} shares</dd></div>
                <div><dt>Minimum investment</dt><dd>{{ i.minInvestment | inr:true }}</dd></div>
                <div><dt>Issue size</dt><dd>{{ i.issueSize | cinr }}</dd></div>
                @if (i.issuePrice) { <div><dt>Issue price</dt><dd>{{ i.issuePrice | inr }}</dd></div> }
                @if (i.listingPrice) { <div><dt>Listed at</dt><dd [class]="i.listingGainPct | tone">{{ i.listingPrice | inr }} ({{ i.listingGainPct | pct }})</dd></div> }
              </dl>
              <mx-ipo-timeline [data]="i" />
              <div class="sub">
                <span class="small muted">Subscribed {{ i.subscription.times }}x by {{ i.subscription.applicants | qty }} applicants</span>
                <span class="meter"><span [style.width.%]="min(100, i.subscription.times * 100)"></span></span>
              </div>
              <div class="actions">
                @if (bidFor(i.id); as b) {
                  <span class="mine">Your bid: {{ b.lots }} lot{{ b.lots > 1 ? 's' : '' }}, {{ b.blockedAmount | inr }} blocked <mx-status [value]="b.status" /></span>
                  @if (i.status === 'OPEN' && b.status === 'ACTIVE') {
                    <button class="chip" (click)="apply(i, b)">Change bid</button>
                    <button class="chip" (click)="withdraw(i)">Withdraw</button>
                  }
                } @else if (i.status === 'OPEN') {
                  <button class="apply" [disabled]="!auth.kycVerified()" (click)="apply(i, null)">Apply</button>
                } @else if (i.status === 'LISTED') {
                  <a class="chip" [routerLink]="['/app/stock', i.symbol]">Trade {{ i.symbol }}</a>
                }
              </div>
            </article>
          } @empty {
            <div class="panel empty"><h3>Nothing here right now</h3><p>The exchange admin publishes new IPOs from the admin console.</p></div>
          }
        </div>
      } @else {
        <section class="panel">
          <div class="table-wrap">
            <table class="grid">
              <thead><tr><th>IPO</th><th class="r">Lots</th><th class="r">Bid price</th><th class="r">Blocked</th><th>Bid</th><th class="r">Allotted</th><th class="r">Debited</th><th class="r">Released</th></tr></thead>
              <tbody>
                @for (b of bids(); track b.bidId) {
                  <tr>
                    <td><b>{{ b.companyName }}</b><br /><small class="muted">{{ b.createdAt | date:'d MMM y' }}</small></td>
                    <td class="r">{{ b.lots }}</td>
                    <td class="r">{{ b.bidPrice | number:'1.2-2' }}{{ b.cutOff ? ' (cut-off)' : '' }}</td>
                    <td class="r">{{ b.blockedAmount | inr }}</td>
                    <td><mx-status [value]="b.status" /></td>
                    <td class="r">{{ b.allotment ? (b.allotment.sharesAllotted | qty) + ' shares' : '-' }}</td>
                    <td class="r">{{ b.allotment?.amountDebited | inr }}</td>
                    <td class="r">{{ b.allotment?.amountReleased | inr }}</td>
                  </tr>
                } @empty {
                  <tr><td colspan="8"><p class="empty">You haven't applied for an IPO yet.</p></td></tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      }
    </div>
  `,
  styles: [`
    .note { padding: 12px 16px; border-radius: 12px; background: var(--mx-indigo-soft); color: var(--mx-indigo-ink); margin-bottom: 16px; }
    .list { display: grid; gap: 16px; }
    .ipo { padding: 20px 22px; display: grid; gap: 16px; }
    .top { display: flex; gap: 14px; align-items: center; }
    .name { flex: 1; }
    .desc { color: var(--mx-muted); max-width: 75ch; }
    .sub { display: grid; gap: 6px; }
    .meter { display: block; height: 6px; border-radius: 3px; background: var(--mx-raised); overflow: hidden; }
    .meter span { display: block; height: 100%; background: var(--mx-marigold); }
    .actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
    .mine { flex: 1; display: inline-flex; align-items: center; gap: 8px; font-weight: 600; }
    .apply { border: 0; border-radius: 10px; background: var(--mx-marigold); color: #1b1300; font: inherit; font-weight: 800; padding: 11px 28px; cursor: pointer; }
    .apply:disabled { opacity: .45; cursor: not-allowed; }
  `],
})
export class IpoPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private notify = inject(Notify);

  protected readonly tabs = [
    { key: 'open', label: 'Open' }, { key: 'upcoming', label: 'Upcoming' }, { key: 'past', label: 'Closed and listed' },
    { key: 'mine', label: 'My applications' },
  ] as const;
  protected readonly tab = signal<'open' | 'upcoming' | 'past' | 'mine'>('open');
  private ipos = signal<Ipo[]>([]);
  protected readonly bids = signal<IpoBid[]>([]);
  protected readonly min = Math.min;

  protected readonly shown = computed(() => {
    const t = this.tab();
    return this.ipos().filter((i) =>
      t === 'open' ? i.status === 'OPEN' : t === 'upcoming' ? i.status === 'UPCOMING' : ['CLOSED', 'ALLOTTED', 'LISTED'].includes(i.status));
  });

  ngOnInit() { this.load(); }

  private load() {
    this.api.ipos().subscribe((l) => this.ipos.set(l));
    this.api.myBids().subscribe((b) => this.bids.set(b));
  }

  protected bidFor(ipoId: number) {
    return this.bids().find((b) => b.ipoId === ipoId && b.status !== 'WITHDRAWN') ?? null;
  }

  protected apply(ipo: Ipo, bid: IpoBid | null) {
    this.dialog.open(IpoApplyDialog, { data: { ipo, bid }, width: '460px', maxWidth: '94vw' }).afterClosed().subscribe((r) => {
      if (r) { this.notify.ok(bid ? 'Bid updated' : `Applied for ${ipo.companyName}`); this.load(); }
    });
  }

  protected withdraw(ipo: Ipo) {
    this.api.withdrawBid(ipo.id).subscribe({
      next: () => { this.notify.ok('Bid withdrawn and money released'); this.load(); },
      error: (e) => this.notify.error(e),
    });
  }
}
