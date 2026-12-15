import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../core/api';
import { MarketStream } from '../core/market-stream.service';
import { Holding, PortfolioSummary, Realized } from '../core/models';
import { Avatar, Flash } from '../shared/bits';
import { FORMAT } from '../shared/format';
import { liveHoldings, totals } from '../shared/live';

const SECTOR_COLORS: Record<string, string> = {
  IT: '#2962ff', BANKING: '#1e2a78', PHARMA: '#0f9d6b', AUTO: '#d63b3b', ENERGY: '#f2a900',
  FMCG: '#8d6e63', METALS: '#546e7a', TELECOM: '#8e24aa', OTHER: '#9aa0b5',
};

@Component({
  selector: 'mx-portfolio',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe, RouterLink, Avatar, Flash, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Portfolio</h1><p>Values update with every tick. Average price follows each buy; sells keep it unchanged.</p></div>
        <div class="seg">
          <button [class.on]="tab() === 'holdings'" (click)="tab.set('holdings')">Holdings</button>
          <button [class.on]="tab() === 'realized'" (click)="tab.set('realized')">Realized P&amp;L</button>
        </div>
      </div>

      <section class="strip panel">
        <div><span>Current value</span><b class="num big" [mxFlash]="sum().current">{{ sum().current | inr }}</b></div>
        <div><span>Invested</span><b class="num">{{ sum().invested | inr }}</b></div>
        <div><span>Total returns</span><b class="num" [class]="sum().pnl | tone">{{ sum().pnl | signed }} <small>{{ sum().pnlPct | pct }}</small></b></div>
        <div><span>Today</span><b class="num" [class]="sum().day | tone">{{ sum().day | signed }} <small>{{ sum().dayPct | pct }}</small></b></div>
        <div><span>Realized, FY {{ summary()?.financialYear }}</span><b class="num" [class]="summary()?.realizedPnlFy | tone">{{ summary()?.realizedPnlFy | signed }}</b></div>
      </section>

      @if (tab() === 'holdings') {
        @if (allocation().length) {
          <section class="panel panel-pad alloc">
            <div class="alloc-head"><h2>Where your money is</h2><span class="muted small">by sector, at current value</span></div>
            <div class="bar" role="img" [attr.aria-label]="allocLabel()">
              @for (a of allocation(); track a.sector) {
                <span [style.width.%]="a.pct" [style.background]="a.color" [title]="a.sector + ' ' + (a.pct | number:'1.0-1') + '%'"></span>
              }
            </div>
            <ul class="legend">
              @for (a of allocation(); track a.sector) {
                <li><i [style.background]="a.color"></i>{{ a.name }} <b class="num">{{ a.pct | number:'1.0-1' }}%</b></li>
              }
            </ul>
          </section>
        }

        <section class="panel">
          <div class="table-wrap">
            <table class="grid">
              <thead><tr>
                <th>Stock</th><th class="r">Qty</th><th class="r">Avg price</th><th class="r">LTP</th>
                <th class="r">Invested</th><th class="r">Current</th><th class="r">P&amp;L</th><th class="r">Today</th><th></th>
              </tr></thead>
              <tbody>
                @for (h of live(); track h.symbol) {
                  <tr class="link" (click)="open(h.symbol)">
                    <td><span class="co"><mx-avatar [symbol]="h.symbol" [size]="30" /><span><b>{{ h.symbol }}</b><small>{{ h.name }}</small></span></span></td>
                    <td class="r">{{ h.quantity | qty }}@if (h.lockedQuantity) { <small class="faint"> ({{ h.lockedQuantity }} locked)</small> }</td>
                    <td class="r">{{ h.avgPrice | number:'1.2-2' }}</td>
                    <td class="r"><span [mxFlash]="h.ltp" class="px">{{ h.ltp | number:'1.2-2' }}</span></td>
                    <td class="r">{{ h.invested | inr }}</td>
                    <td class="r">{{ h.currentValue | inr }}</td>
                    <td class="r" [class]="h.unrealizedPnl | tone"><b>{{ h.unrealizedPnl | signed }}</b><small> {{ h.unrealizedPnlPct | pct }}</small></td>
                    <td class="r" [class]="h.dayPnl | tone">{{ h.dayPnl | signed }}</td>
                    <td class="r"><a class="chip sell" [routerLink]="['/app/stock', h.symbol]" [queryParams]="{ side: 'SELL' }" (click)="$event.stopPropagation()">Sell</a></td>
                  </tr>
                } @empty {
                  <tr><td colspan="9"><div class="empty"><h3>No holdings yet</h3><p>Shares you buy, or receive from an IPO, appear here. <a routerLink="/app/explore">Find a stock</a></p></div></td></tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      } @else {
        <section class="panel">
          <div class="table-wrap">
            <table class="grid">
              <thead><tr><th>Sold on</th><th>Stock</th><th class="r">Qty</th><th class="r">Avg buy</th><th class="r">Sell price</th><th class="r">Charges</th><th class="r">Realized P&amp;L</th></tr></thead>
              <tbody>
                @for (r of realized(); track r.orderId) {
                  <tr>
                    <td class="muted">{{ r.soldAt | date:'d MMM y, HH:mm' }}</td>
                    <td><b>{{ r.symbol }}</b></td>
                    <td class="r">{{ r.quantity | qty }}</td>
                    <td class="r">{{ r.avgBuyPrice | number:'1.2-2' }}</td>
                    <td class="r">{{ r.sellPrice | number:'1.2-2' }}</td>
                    <td class="r">{{ r.charges | inr }}</td>
                    <td class="r" [class]="r.realizedPnl | tone"><b>{{ r.realizedPnl | signed }}</b></td>
                  </tr>
                } @empty {
                  <tr><td colspan="7"><p class="empty">Profit or loss is booked here when you sell shares.</p></td></tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      }
    </div>
  `,
  styles: [`
    .strip { display: grid; grid-template-columns: 1.3fr repeat(4, 1fr); gap: 16px; padding: 18px 22px; margin-bottom: 20px; align-items: end; }
    .strip span { display: block; font-size: 13px; color: var(--mx-muted); font-weight: 600; }
    .strip b { font-size: 17px; font-weight: 750; }
    .strip .big { font-size: 26px; font-weight: 800; letter-spacing: -0.02em; border-radius: 6px; }
    .strip small { font-size: 13px; font-weight: 650; }
    .alloc { margin-bottom: 20px; }
    .alloc-head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 12px; }
    .bar { display: flex; height: 14px; border-radius: 7px; overflow: hidden; gap: 2px; background: var(--mx-raised); }
    .bar span { display: block; height: 100%; }
    .legend { list-style: none; margin: 12px 0 0; padding: 0; display: flex; flex-wrap: wrap; gap: 8px 20px; font-size: 13.5px; }
    .legend i { display: inline-block; width: 10px; height: 10px; border-radius: 3px; margin-right: 6px; }
    .co { display: flex; align-items: center; gap: 10px; }
    .co small { display: block; color: var(--mx-muted); font-size: 12.5px; max-width: 220px; overflow: hidden; text-overflow: ellipsis; }
    .px { padding: 2px 4px; border-radius: 4px; }
    .chip.sell { text-decoration: none; padding: 4px 12px; color: var(--mx-loss); border-color: color-mix(in srgb, var(--mx-loss) 40%, transparent); }
    @media (max-width: 960px) { .strip { grid-template-columns: 1fr 1fr; } }
  `],
})
export class Portfolio implements OnInit {
  private api = inject(Api);
  private market = inject(MarketStream);
  private router = inject(Router);

  protected readonly tab = signal<'holdings' | 'realized'>('holdings');
  private holdings = signal<Holding[]>([]);
  protected readonly summary = signal<PortfolioSummary | null>(null);
  protected readonly realized = signal<Realized[]>([]);

  protected readonly live = computed(() =>
    liveHoldings(this.holdings(), this.market.ticks()).sort((a, b) => b.currentValue - a.currentValue));
  protected readonly sum = computed(() => totals(this.live()));

  protected readonly allocation = computed(() => {
    const by = new Map<string, number>();
    for (const h of this.live()) by.set(h.sector ?? 'OTHER', (by.get(h.sector ?? 'OTHER') ?? 0) + h.currentValue);
    const total = [...by.values()].reduce((a, b) => a + b, 0);
    return [...by.entries()].sort((a, b) => b[1] - a[1]).map(([sector, value]) => ({
      sector, value, pct: total ? (value / total) * 100 : 0, color: SECTOR_COLORS[sector] ?? SECTOR_COLORS['OTHER'],
      name: sector.length <= 4 ? sector : sector.charAt(0) + sector.slice(1).toLowerCase(),
    }));
  });
  protected readonly allocLabel = computed(() => this.allocation().map((a) => `${a.name} ${a.pct.toFixed(0)}%`).join(', '));

  ngOnInit() {
    this.api.holdings().subscribe((r) => this.holdings.set(r.holdings));
    this.api.summary().subscribe((s) => this.summary.set(s));
    this.api.realized().subscribe((p) => this.realized.set(p.content));
  }

  protected open(symbol: string) { this.router.navigate(['/app/stock', symbol]); }
}
