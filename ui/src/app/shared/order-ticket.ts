import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { catchError, debounceTime, of, switchMap } from 'rxjs';
import { Api, newIdempotencyKey } from '../core/api';
import { AuthService } from '../core/auth.service';
import { Order, OrderPreview } from '../core/models';
import { errorText } from '../core/notify.service';
import { FORMAT } from './format';
import { Icon } from './icon';

/** Buy / sell panel. Shows the live estimate, charges and what will be blocked, then places a market order. */
@Component({
  selector: 'mx-order-ticket',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DecimalPipe, RouterLink, Icon, ...FORMAT],
  template: `
    <div class="ticket" [class.sell]="side() === 'SELL'">
      <div class="tabs" role="tablist">
        <button role="tab" [class.on]="side() === 'BUY'" (click)="setSide('BUY')">Buy</button>
        <button role="tab" [class.on]="side() === 'SELL'" (click)="setSide('SELL')">Sell</button>
      </div>

      <div class="body">
        <label class="qty-label" for="qty">Quantity</label>
        <div class="qty">
          <button type="button" (click)="bump(-1)" aria-label="Decrease quantity"><mx-icon name="minus" [size]="18" /></button>
          <input id="qty" type="number" min="1" max="10000" [value]="qty()" (input)="setQty($any($event.target).value)" />
          <button type="button" (click)="bump(1)" aria-label="Increase quantity"><mx-icon name="plus" [size]="18" /></button>
        </div>
        <p class="hint">Market order at the live price{{ side() === 'SELL' && preview()?.availableQuantity !== null && preview()?.availableQuantity !== undefined ? ' · you can sell ' + preview()!.availableQuantity : '' }}</p>

        <dl class="est">
          <div><dt>Price</dt><dd class="num">{{ ltp() | number:'1.2-2' }}</dd></div>
          <div><dt>Order value</dt><dd class="num">{{ ltp() * qty() | inr }}</dd></div>
          <div>
            <dt><button class="link" (click)="showCharges.set(!showCharges())">Charges <mx-icon [name]="showCharges() ? 'down' : 'right'" [size]="14" /></button></dt>
            <dd class="num">{{ preview()?.charges?.total | inr }}</dd>
          </div>
          @if (showCharges() && preview()?.charges; as c) {
            <div class="sub"><dt>Brokerage</dt><dd class="num">{{ preview()!.charges.brokerage | inr }}</dd></div>
            <div class="sub"><dt>STT</dt><dd class="num">{{ preview()!.charges.stt | inr }}</dd></div>
            <div class="sub"><dt>Exchange fee</dt><dd class="num">{{ preview()!.charges.exchange | inr }}</dd></div>
            <div class="sub"><dt>GST</dt><dd class="num">{{ preview()!.charges.gst | inr }}</dd></div>
            @if (side() === 'BUY') { <div class="sub"><dt>Stamp duty</dt><dd class="num">{{ preview()!.charges.stamp | inr }}</dd></div> }
          }
          @if (side() === 'BUY') {
            <div class="strong"><dt>Funds to block</dt><dd class="num">{{ preview()?.amountToBlock | inr }}</dd></div>
            <div><dt>Available</dt><dd class="num">{{ preview()?.availableBalance | inr }}</dd></div>
          } @else {
            <div class="strong"><dt>You receive about</dt><dd class="num">{{ preview()?.estimatedTotal | inr }}</dd></div>
          }
        </dl>

        @if (preview() && !preview()!.canPlace && preview()!.reasonCode) {
          <p class="why">
            <mx-icon name="alert" [size]="18" />
            <span>{{ preview()!.message }}
              @if (preview()!.reasonCode === 'KYC_REQUIRED') { <a routerLink="/app/profile">Verify PAN</a> }
              @if (preview()!.reasonCode === 'INSUFFICIENT_BALANCE') { <a routerLink="/app/wallet">Add money</a> }
            </span>
          </p>
        }

        <button class="place" [disabled]="busy() || !canPlace()" (click)="place()">
          {{ busy() ? 'Placing order' : (side() === 'BUY' ? 'Buy ' : 'Sell ') + qty() + ' ' + symbol() }}
        </button>
        <p class="hint center">Funds are blocked first and only the exact amount is debited.</p>

        @if (result(); as r) {
          <div class="result" [class.ok]="r.status === 'EXECUTED'" role="status">
            @if (r.status === 'EXECUTED') {
              <b>{{ r.side === 'BUY' ? 'Bought' : 'Sold' }} {{ r.quantity }} {{ r.symbol }} at {{ r.fillPrice | number:'1.2-2' }}</b>
              <span>Net {{ r.side === 'BUY' ? 'paid' : 'received' }} {{ r.netAmount | inr }}, including {{ r.charges?.total | inr }} charges.</span>
            } @else {
              <b>Order {{ r.status.toLowerCase() }}</b>
              <span>{{ r.reasonMessage }}</span>
            }
          </div>
        }
        @if (error()) { <div class="result" role="alert"><b>Order not placed</b><span>{{ error() }}</span></div> }
      </div>
    </div>
  `,
  styles: [`
    .ticket { background: var(--mx-surface); border: 1px solid var(--mx-line); border-radius: 14px; overflow: hidden;
      --tone: var(--mx-gain); }
    .ticket.sell { --tone: var(--mx-loss); }
    .tabs { display: grid; grid-template-columns: 1fr 1fr; border-bottom: 1px solid var(--mx-line); }
    .tabs button { border: 0; background: transparent; font: inherit; font-weight: 750; padding: 14px; cursor: pointer; color: var(--mx-muted);
      border-bottom: 2.5px solid transparent; }
    .tabs button.on { color: var(--tone); border-bottom-color: var(--tone); }
    .body { padding: 18px 20px 20px; }
    .qty-label { font-size: 13px; color: var(--mx-muted); font-weight: 600; }
    .qty { display: grid; grid-template-columns: 44px 1fr 44px; margin-top: 6px; border: 1.5px solid var(--mx-line-strong); border-radius: 10px; overflow: hidden; }
    .qty:focus-within { border-color: var(--tone); }
    .qty button { border: 0; background: var(--mx-raised); color: var(--mx-ink); cursor: pointer; display: grid; place-items: center; }
    .qty input { border: 0; outline: 0; text-align: center; font: inherit; font-size: 18px; font-weight: 750; background: var(--mx-surface);
      color: var(--mx-ink); height: 44px; width: 100%; -moz-appearance: textfield; font-variant-numeric: tabular-nums; }
    .qty input::-webkit-inner-spin-button { -webkit-appearance: none; }
    .hint { font-size: 12.5px; color: var(--mx-faint); margin-top: 6px; }
    .center { text-align: center; }
    .est { margin: 16px 0; display: grid; gap: 8px; }
    .est div { display: flex; justify-content: space-between; font-size: 14px; }
    .est dt { color: var(--mx-muted); }
    .est dd { margin: 0; font-weight: 650; }
    .est .sub { font-size: 13px; padding-left: 12px; }
    .est .sub dt, .est .sub dd { color: var(--mx-faint); font-weight: 500; }
    .est .strong { border-top: 1px dashed var(--mx-line-strong); padding-top: 8px; }
    .est .strong dd { font-weight: 800; }
    .link { border: 0; background: transparent; padding: 0; font: inherit; color: var(--mx-muted); cursor: pointer; display: inline-flex; align-items: center; gap: 2px; }
    .why { display: flex; gap: 8px; align-items: flex-start; font-size: 13.5px; color: var(--mx-warn); margin-bottom: 12px; }
    .why a { margin-left: 4px; font-weight: 700; }
    .place { width: 100%; height: 48px; border: 0; border-radius: 11px; background: var(--tone); color: #fff; font: inherit; font-size: 16px;
      font-weight: 800; cursor: pointer; }
    .place:disabled { opacity: .45; cursor: not-allowed; }
    .result { margin-top: 14px; padding: 12px 14px; border-radius: 10px; background: var(--mx-loss-soft); color: var(--mx-loss); display: grid; gap: 2px; font-size: 14px; }
    .result.ok { background: var(--mx-gain-soft); color: var(--mx-gain); }
    .result span { color: var(--mx-ink); }
  `],
})
export class OrderTicket {
  readonly symbol = input.required<string>();
  readonly ltp = input.required<number>();
  readonly initialSide = input<'BUY' | 'SELL'>('BUY');
  readonly placed = output<Order>();

  private api = inject(Api);
  protected readonly auth = inject(AuthService);

  protected readonly side = signal<'BUY' | 'SELL'>('BUY');
  protected readonly qty = signal(1);
  protected readonly busy = signal(false);
  protected readonly showCharges = signal(false);
  protected readonly result = signal<Order | null>(null);
  protected readonly error = signal<string | null>(null);
  private refreshTick = signal(0);
  private sideTouched = false;

  private request = computed(() => ({ symbol: this.symbol(), side: this.side(), quantity: this.qty(), n: this.refreshTick() }));

  protected readonly preview = toSignal(
    toObservable(this.request).pipe(
      debounceTime(250),
      switchMap((r) => this.api.preview({ symbol: r.symbol, side: r.side, quantity: r.quantity }).pipe(catchError(() => of(null)))),
    ),
    { initialValue: null as OrderPreview | null },
  );

  protected readonly canPlace = computed(() => {
    const p = this.preview();
    return !!p && p.canPlace && this.qty() >= 1 && this.qty() <= 10000;
  });

  ngOnInit() {
    if (!this.sideTouched) this.side.set(this.initialSide());
  }

  protected setSide(s: 'BUY' | 'SELL') { this.sideTouched = true; this.side.set(s); this.result.set(null); this.error.set(null); }

  protected setQty(v: string) {
    const n = Math.floor(Number(v));
    this.qty.set(isFinite(n) && n > 0 ? Math.min(n, 10000) : 1);
  }

  protected bump(d: number) { this.qty.set(Math.max(1, Math.min(10000, this.qty() + d))); }

  protected place() {
    this.busy.set(true);
    this.result.set(null);
    this.error.set(null);
    this.api.placeOrder({ symbol: this.symbol(), side: this.side(), quantity: this.qty() }, newIdempotencyKey()).subscribe({
      next: (o) => {
        this.result.set(o);
        this.busy.set(false);
        this.refreshTick.update((n) => n + 1);
        this.placed.emit(o);
      },
      error: (e) => {
        this.error.set(errorText(e));
        this.busy.set(false);
      },
    });
  }
}
