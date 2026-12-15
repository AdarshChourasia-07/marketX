import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Api } from '../core/api';
import { AuthService } from '../core/auth.service';
import { MarketStream } from '../core/market-stream.service';
import { Holding, Ipo, Movers, Order, Wallet, Watchlist } from '../core/models';
import { UserStream } from '../core/user-stream.service';
import { Avatar, Change, Flash, Status } from '../shared/bits';
import { FORMAT } from '../shared/format';
import { Icon } from '../shared/icon';
import { liveHoldings, totals } from '../shared/live';

@Component({
  selector: 'mx-dashboard',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DatePipe, DecimalPipe, Avatar, Change, Flash, Status, Icon, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ greeting() }}, {{ auth.firstName() }}</h1>
          <p>{{ today | date:'EEEE, d MMMM' }}</p>
        </div>
        <a class="cta" routerLink="/app/explore"><mx-icon name="explore" [size]="18" />Find stocks</a>
      </div>

      @if (!auth.kycVerified()) {
        <a class="kyc" routerLink="/app/profile">
          <mx-icon name="shield" />
          <span><b>Verify your PAN to start trading.</b> It usually takes a few seconds.</span>
          <mx-icon name="right" />
        </a>
      }

      <section class="worth panel">
        <div class="worth-main">
          <span class="lbl">Portfolio value</span>
          <span class="big num" [mxFlash]="sum().current">{{ sum().current | inr }}</span>
          <div class="pnl">
            <span>Today <b class="num" [class]="sum().day | tone">{{ sum().day | signed }} ({{ sum().dayPct | pct }})</b></span>
            <span>Overall <b class="num" [class]="sum().pnl | tone">{{ sum().pnl | signed }} ({{ sum().pnlPct | pct }})</b></span>
          </div>
        </div>
        <div class="worth-side">
          <div><span class="lbl">Invested</span><b class="num">{{ sum().invested | inr }}</b></div>
          <div><span class="lbl">Available to trade</span><b class="num">{{ wallet()?.available | inr }}</b></div>
          <a routerLink="/app/wallet" class="small">Add money</a>
        </div>
      </section>

      <div class="grid-2">
        <div class="stack">
          <section class="panel">
            <div class="panel-head">
              <h2>Watchlist</h2>
              @if (watchlists().length > 1) {
                <div class="seg">
                  @for (w of watchlists(); track w.id; let i = $index) {
                    <button [class.on]="i === wIndex()" (click)="wIndex.set(i)">{{ w.name }}</button>
                  }
                </div>
              }
            </div>
            @if (watchRows(); as rows) {
              @for (r of rows; track r.symbol) {
                <a class="wrow" [routerLink]="['/app/stock', r.symbol]">
                  <mx-avatar [symbol]="r.symbol" [size]="32" />
                  <span class="wname"><b>{{ r.symbol }}</b><small>{{ r.name }}</small></span>
                  <span class="num px" [mxFlash]="r.ltp">{{ r.ltp | number:'1.2-2' }}</span>
                  <mx-change [change]="r.change" [pct]="r.changePct" />
                </a>
              } @empty {
                <p class="empty">Add stocks from their page with the star button to watch them here.</p>
              }
            }
          </section>

          <section class="panel">
            <div class="panel-head"><h2>Your holdings</h2><a routerLink="/app/portfolio" class="small">Open portfolio</a></div>
            @for (h of topHoldings(); track h.symbol) {
              <a class="wrow" [routerLink]="['/app/stock', h.symbol]">
                <mx-avatar [symbol]="h.symbol" [size]="32" />
                <span class="wname"><b>{{ h.symbol }}</b><small>{{ h.quantity | qty }} shares, avg {{ h.avgPrice | number:'1.2-2' }}</small></span>
                <span class="num px">{{ h.currentValue | inr }}</span>
                <span class="num" [class]="h.unrealizedPnl | tone">{{ h.unrealizedPnlPct | pct }}</span>
              </a>
            } @empty {
              <p class="empty">You don't own any shares yet. Buy one from Explore to see it here.</p>
            }
          </section>
        </div>

        <div class="stack">
          @if (movers(); as m) {
            <section class="panel">
              <div class="panel-head">
                <h2>Market movers</h2>
                <div class="seg">
                  <button [class.on]="moverTab() === 'gainers'" (click)="moverTab.set('gainers')">Gainers</button>
                  <button [class.on]="moverTab() === 'losers'" (click)="moverTab.set('losers')">Losers</button>
                  <button [class.on]="moverTab() === 'active'" (click)="moverTab.set('active')">Active</button>
                </div>
              </div>
              @for (s of m[moverTab()]; track s.symbol) {
                <a class="wrow" [routerLink]="['/app/stock', s.symbol]">
                  <mx-avatar [symbol]="s.symbol" [color]="s.logoColor" [size]="32" />
                  <span class="wname"><b>{{ s.symbol }}</b><small>{{ s.name }}</small></span>
                  <span class="num px">{{ s.ltp | number:'1.2-2' }}</span>
                  <mx-change [change]="s.change" [pct]="s.changePct" [showAbs]="false" />
                </a>
              }
            </section>
          }

          @if (openIpo(); as ipo) {
            <section class="panel panel-pad ipo">
              <div class="ipo-top">
                <mx-avatar [symbol]="ipo.symbol" [size]="40" />
                <div><h3>{{ ipo.companyName }}</h3><span class="muted small">IPO open until {{ ipo.closeDate | date:'d MMM' }}</span></div>
              </div>
              <div class="ipo-facts">
                <span><small>Price band</small><b class="num">₹{{ ipo.priceBandLow }}–{{ ipo.priceBandHigh }}</b></span>
                <span><small>Minimum</small><b class="num">{{ ipo.minInvestment | inr:true }}</b></span>
                <span><small>Subscribed</small><b class="num">{{ ipo.subscription.times }}x</b></span>
              </div>
              <a routerLink="/app/ipo" class="apply">Apply now</a>
            </section>
          }

          <section class="panel">
            <div class="panel-head"><h2>Recent orders</h2><a routerLink="/app/orders" class="small">All orders</a></div>
            @for (o of orders(); track o.id) {
              <div class="orow">
                <span class="side" [class.buy]="o.side === 'BUY'">{{ o.side === 'BUY' ? 'Buy' : 'Sell' }}</span>
                <span class="wname"><b>{{ o.symbol }}</b><small>{{ o.quantity | qty }} at {{ (o.fillPrice ?? o.quotePrice) | number:'1.2-2' }}</small></span>
                <mx-status [value]="o.status" />
              </div>
            } @empty {
              <p class="empty">No orders yet.</p>
            }
          </section>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .cta { display: inline-flex; align-items: center; gap: 8px; background: var(--mx-indigo); color: #fff; padding: 10px 16px;
      border-radius: 10px; font-weight: 700; text-decoration: none !important; }
    :host-context(html.dark) .cta { color: #0d1221; }
    .kyc { display: flex; align-items: center; gap: 12px; padding: 14px 18px; margin-bottom: 20px; border-radius: 12px;
      background: color-mix(in srgb, var(--mx-marigold) 16%, var(--mx-surface)); color: var(--mx-ink); border: 1px solid color-mix(in srgb, var(--mx-marigold) 45%, transparent); text-decoration: none !important; }
    .kyc span { flex: 1; }
    .worth { display: grid; grid-template-columns: 1fr auto; gap: 24px; padding: 22px 24px; margin-bottom: 20px; align-items: end; }
    .lbl { display: block; font-size: 13px; color: var(--mx-muted); font-weight: 600; }
    .big { display: inline-block; font-size: clamp(30px, 4vw, 42px); font-weight: 800; letter-spacing: -0.03em; border-radius: 6px; }
    .pnl { display: flex; gap: 28px; flex-wrap: wrap; margin-top: 6px; color: var(--mx-muted); font-size: 14px; }
    .worth-side { display: grid; grid-auto-flow: column; gap: 28px; align-items: end; }
    .worth-side b { font-size: 17px; }
    .wrow { display: grid; grid-template-columns: auto minmax(0, 1fr) auto auto; gap: 12px; align-items: center; padding: 10px 20px;
      color: var(--mx-ink); text-decoration: none !important; border-top: 1px solid var(--mx-line); }
    .wrow:hover { background: var(--mx-raised); }
    .wname { min-width: 0; }
    .wname small { display: block; color: var(--mx-muted); font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .px { font-weight: 700; text-align: right; border-radius: 4px; padding: 0 2px; }
    .orow { display: grid; grid-template-columns: auto 1fr auto; gap: 12px; align-items: center; padding: 10px 20px; border-top: 1px solid var(--mx-line); }
    .side { font-size: 12px; font-weight: 750; width: 40px; color: var(--mx-loss); }
    .side.buy { color: var(--mx-gain); }
    .ipo-top { display: flex; gap: 12px; align-items: center; }
    .ipo-facts { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin: 16px 0; }
    .ipo-facts small { display: block; color: var(--mx-muted); font-size: 12px; }
    .apply { display: block; text-align: center; padding: 10px; border-radius: 10px; background: var(--mx-marigold); color: #1b1300;
      font-weight: 750; text-decoration: none !important; }
    @media (max-width: 760px) {
      .worth { grid-template-columns: 1fr; }
      .worth-side { grid-auto-flow: row; grid-template-columns: 1fr 1fr; }
      .wrow { gap: 8px; padding: 10px 14px; } .wrow mx-change { font-size: 13px; } .wname b { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
      .wrow { padding: 10px 14px; }
    }
  `],
})
export class Dashboard implements OnInit {
  protected readonly auth = inject(AuthService);
  private api = inject(Api);
  private market = inject(MarketStream);
  private stream = inject(UserStream);
  private destroyRef = inject(DestroyRef);
  protected readonly today = new Date();

  protected readonly wallet = signal<Wallet | null>(null);
  protected readonly holdings = signal<Holding[]>([]);
  protected readonly watchlists = signal<Watchlist[]>([]);
  protected readonly movers = signal<Movers | null>(null);
  protected readonly orders = signal<Order[]>([]);
  protected readonly openIpo = signal<Ipo | null>(null);
  protected readonly wIndex = signal(0);
  protected readonly moverTab = signal<'gainers' | 'losers' | 'active'>('gainers');

  protected readonly live = computed(() => liveHoldings(this.holdings(), this.market.ticks()));
  protected readonly sum = computed(() => totals(this.live()));
  protected readonly topHoldings = computed(() => [...this.live()].sort((a, b) => b.currentValue - a.currentValue).slice(0, 5));

  protected readonly watchRows = computed(() => {
    const w = this.watchlists()[this.wIndex()];
    if (!w) return [];
    const ticks = this.market.ticks();
    return w.items.map((i) => {
      const t = ticks[i.symbol];
      return t ? { symbol: i.symbol, name: i.name, ltp: t.p, change: t.c, changePct: t.cp } : i;
    });
  });

  protected readonly greeting = computed(() => {
    const h = new Date().getHours();
    return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
  });

  ngOnInit() {
    this.load();
    this.stream.walletChanged.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.load());
    this.api.watchlists().subscribe((w) => this.watchlists.set(w));
    this.api.movers(5).subscribe((m) => this.movers.set(m));
    this.api.ipos('OPEN').subscribe((l) => this.openIpo.set(l[0] ?? null));
  }

  private load() {
    this.api.wallet().subscribe((w) => this.wallet.set(w));
    this.api.holdings().subscribe((h) => this.holdings.set(h.holdings));
    this.api.orders({ size: 5 }).subscribe((p) => this.orders.set(p.content));
  }
}
