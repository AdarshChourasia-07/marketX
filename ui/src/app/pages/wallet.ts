import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Api, newIdempotencyKey } from '../core/api';
import { AuthService } from '../core/auth.service';
import { LedgerEntry, Wallet } from '../core/models';
import { Notify, errorText } from '../core/notify.service';
import { FORMAT } from '../shared/format';
import { Icon } from '../shared/icon';

const TYPES = [
  { value: '', label: 'All' }, { value: 'ADD', label: 'Added' }, { value: 'WITHDRAW', label: 'Withdrawn' },
  { value: 'DEBIT', label: 'Paid' }, { value: 'CREDIT', label: 'Received' }, { value: 'BLOCK', label: 'Blocked' },
  { value: 'RELEASE', label: 'Released' },
];

@Component({
  selector: 'mx-wallet',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink, Icon, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Wallet</h1><p>Every rupee in or out is a ledger entry. Blocked money is reserved for pending orders and IPO bids.</p></div>
      </div>

      <div class="grid-2">
        <section class="panel panel-pad bal">
          <span class="lbl">Available to trade</span>
          <b class="big num">{{ wallet()?.available | inr }}</b>
          <div class="parts">
            <span><small>Total balance</small><b class="num">{{ wallet()?.total | inr }}</b></span>
            <span><small>Blocked</small><b class="num">{{ wallet()?.blocked | inr }}</b></span>
          </div>
        </section>

        <section class="panel panel-pad move">
          <div class="seg">
            <button [class.on]="mode() === 'add'" (click)="mode.set('add')">Add money</button>
            <button [class.on]="mode() === 'withdraw'" (click)="mode.set('withdraw')">Withdraw</button>
          </div>
          <label class="amount">
            <span>₹</span>
            <input type="number" min="100" step="100" [value]="amount() || ''" placeholder="0"
                   (input)="amount.set(+$any($event.target).value)" aria-label="Amount in rupees" />
          </label>
          <div class="chips">
            @for (q of quick; track q) { <button class="chip" (click)="amount.set(q)">{{ q | inr:true }}</button> }
          </div>
          @if (mode() === 'withdraw' && !auth.kycVerified()) {
            <p class="warn">Withdrawals need verified KYC. <a routerLink="/app/profile">Verify PAN</a></p>
          }
          @if (error()) { <p class="warn" role="alert">{{ error() }}</p> }
          <button class="go" [disabled]="busy() || amount() < 100" (click)="submit()">
            {{ busy() ? 'Working' : mode() === 'add' ? 'Add ' + (amount() | inr:true) : 'Withdraw ' + (amount() | inr:true) }}
          </button>
          <p class="faint small">{{ mode() === 'add' ? 'Credited instantly. Up to ₹10,00,000 per request and ₹25,00,000 a day.' : 'Paid out from your available balance.' }}</p>
        </section>
      </div>

      <section class="panel statement">
        <div class="panel-head">
          <h2>Statement</h2>
          <button class="chip" (click)="csv()"><mx-icon name="download" [size]="16" /> Last 30 days as CSV</button>
        </div>
        <div class="chips types">
          @for (t of types; track t.value) {
            <button class="chip" [class.on]="type() === t.value" (click)="setType(t.value)">{{ t.label }}</button>
          }
        </div>
        <div class="table-wrap">
          <table class="grid">
            <thead><tr><th>Date</th><th>Description</th><th>Type</th><th class="r">Amount</th><th class="r">Available after</th><th class="r">Balance after</th></tr></thead>
            <tbody>
              @for (e of entries(); track e.id) {
                <tr>
                  <td class="muted">{{ e.createdAt | date:'d MMM, HH:mm' }}</td>
                  <td>{{ e.description }}</td>
                  <td><span class="badge" [class]="'badge ' + typeTone(e.type)">{{ typeLabel(e.type) }}</span></td>
                  <td class="r" [class]="sign(e.type) > 0 ? 'gain' : sign(e.type) < 0 ? 'loss' : ''">
                    <b>{{ sign(e.type) > 0 ? '+' : sign(e.type) < 0 ? '-' : '' }}{{ e.amount | inr }}</b>
                  </td>
                  <td class="r">{{ e.availableAfter | inr }}</td>
                  <td class="r">{{ e.totalAfter | inr }}</td>
                </tr>
              } @empty {
                <tr><td colspan="6"><p class="empty">No entries yet. Add money to get started.</p></td></tr>
              }
            </tbody>
          </table>
        </div>
        @if (more()) { <div class="pager"><button class="chip" (click)="next()">Show more</button></div> }
      </section>
    </div>
  `,
  styles: [`
    .bal .lbl { display: block; font-size: 13px; color: var(--mx-muted); font-weight: 600; }
    .bal .big { display: block; font-size: clamp(32px, 4vw, 44px); font-weight: 800; letter-spacing: -0.03em; margin: 4px 0 18px; }
    .parts { display: flex; gap: 32px; }
    .parts small { display: block; color: var(--mx-muted); font-size: 12.5px; }
    .move { display: grid; gap: 14px; }
    .amount { display: flex; align-items: center; gap: 6px; border: 1.5px solid var(--mx-line-strong); border-radius: 12px; padding: 0 14px; }
    .amount:focus-within { border-color: var(--mx-indigo); }
    .amount span { font-size: 22px; font-weight: 700; color: var(--mx-muted); }
    .amount input { border: 0; outline: 0; background: transparent; font: inherit; font-size: 26px; font-weight: 800; height: 56px; width: 100%;
      color: var(--mx-ink); font-variant-numeric: tabular-nums; -moz-appearance: textfield; }
    .amount input::-webkit-inner-spin-button { -webkit-appearance: none; }
    .warn { color: var(--mx-warn); font-size: 14px; }
    .go { height: 48px; border: 0; border-radius: 11px; background: var(--mx-indigo); color: #fff; font: inherit; font-weight: 800; font-size: 15.5px; cursor: pointer; }
    :host-context(html.dark) .go { color: #0d1221; }
    .go:disabled { opacity: .45; cursor: not-allowed; }
    .statement { margin-top: 20px; }
    .types { padding: 0 20px 12px; }
    .pager { display: flex; justify-content: center; padding: 12px; border-top: 1px solid var(--mx-line); }
  `],
})
export class WalletPage implements OnInit {
  private api = inject(Api);
  private notify = inject(Notify);
  protected readonly auth = inject(AuthService);

  protected readonly types = TYPES;
  protected readonly quick = [1000, 5000, 10000, 50000, 100000];
  protected readonly wallet = signal<Wallet | null>(null);
  protected readonly entries = signal<LedgerEntry[]>([]);
  protected readonly mode = signal<'add' | 'withdraw'>('add');
  protected readonly amount = signal(10000);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly type = signal('');
  protected readonly more = signal(false);
  private page = 0;

  ngOnInit() { this.refresh(); }

  private refresh() {
    this.api.wallet().subscribe((w) => this.wallet.set(w));
    this.page = 0;
    this.loadEntries(false);
  }

  private loadEntries(append: boolean) {
    this.api.ledger({ type: this.type(), page: this.page, size: 25 }).subscribe((p) => {
      this.entries.set(append ? [...this.entries(), ...p.content] : p.content);
      this.more.set(p.page + 1 < p.totalPages);
    });
  }

  protected setType(t: string) { this.type.set(t); this.page = 0; this.loadEntries(false); }
  protected next() { this.page++; this.loadEntries(true); }

  protected submit() {
    this.busy.set(true);
    this.error.set(null);
    const amt = this.amount();
    const call = this.mode() === 'add' ? this.api.addMoney(amt, newIdempotencyKey()) : this.api.withdraw(amt, newIdempotencyKey());
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.notify.ok(this.mode() === 'add' ? 'Money added' : 'Withdrawal processed');
        this.refresh();
      },
      error: (e) => { this.busy.set(false); this.error.set(errorText(e)); },
    });
  }

  protected csv() {
    this.api.download('/wallet/ledger/export.csv', 'marketx-statement.csv').subscribe({ error: (e) => this.notify.error(e) });
  }

  protected sign(t: string) { return t === 'ADD' || t === 'CREDIT' ? 1 : t === 'WITHDRAW' || t === 'DEBIT' ? -1 : 0; }
  protected typeLabel(t: string) { return TYPES.find((x) => x.value === t)?.label ?? t; }
  protected typeTone(t: string) { return this.sign(t) > 0 ? 'ok' : this.sign(t) < 0 ? 'bad' : t === 'BLOCK' ? 'warn' : 'info'; }
}
