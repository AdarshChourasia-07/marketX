import { ChangeDetectionStrategy, Component, DestroyRef, computed, effect, inject, input, signal, viewChild } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { MatMenuModule } from '@angular/material/menu';
import { switchMap } from 'rxjs';
import { Api } from '../core/api';
import { MarketStream } from '../core/market-stream.service';
import { Candle, Holding, StockDetail, Watchlist } from '../core/models';
import { Notify } from '../core/notify.service';
import { Avatar, Change, Flash } from '../shared/bits';
import { FORMAT } from '../shared/format';
import { Icon } from '../shared/icon';
import { OrderTicket } from '../shared/order-ticket';
import { PriceChart } from '../shared/price-chart';

@Component({
  selector: 'mx-stock',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe, RouterLink, MatMenuModule, Avatar, Change, Flash, Icon, OrderTicket, PriceChart, ...FORMAT],
  template: `
    <div class="page">
      @if (stock(); as s) {
        <a routerLink="/app/explore" class="back small">Explore</a>
        <div class="head">
          <mx-avatar [symbol]="s.symbol" [color]="s.logoColor" [size]="52" />
          <div class="title">
            <h1>{{ s.name }}</h1>
            <div class="tags"><span class="badge info">{{ s.symbol }}</span><span class="badge">{{ s.sector }}</span>
              @if (s.status === 'HALTED') { <span class="badge bad">Trading halted</span> }</div>
          </div>
          <button class="star" [class.on]="watched()" [matMenuTriggerFor]="wl" [attr.aria-label]="watched() ? 'In your watchlist' : 'Add to watchlist'">
            <mx-icon name="star" />
          </button>
          <mat-menu #wl="matMenu" xPosition="before">
            @for (w of watchlists(); track w.id) {
              <button mat-menu-item (click)="toggleWatch(w)">
                <mx-icon [name]="inList(w) ? 'check' : 'plus'" [size]="18" /> {{ inList(w) ? 'Remove from' : 'Add to' }} {{ w.name }}
              </button>
            }
          </mat-menu>
        </div>

        <div class="price-row">
          <span class="ltp num" [mxFlash]="s.ltp">{{ s.ltp | inr }}</span>
          <mx-change [change]="s.change" [pct]="s.changePct" />
          <span class="muted small">today, vs previous close {{ s.prevClose | number:'1.2-2' }}</span>
        </div>
        @if (s.status === 'HALTED') {
          <p class="halt"><mx-icon name="pause" [size]="18" />{{ s.haltReason || 'Trading is paused by the exchange.' }}</p>
        }

        <div class="grid-2">
          <div class="stack">
            <section class="panel chart-panel">
              <div class="chart-bar">
                <div class="seg">
                  @for (r of ranges; track r) { <button [class.on]="range() === r" (click)="range.set(r)">{{ r }}</button> }
                </div>
                <div class="seg">
                  <button [class.on]="kind() === 'area'" (click)="kind.set('area')">Line</button>
                  <button [class.on]="kind() === 'candle'" (click)="kind.set('candle')">Candles</button>
                </div>
              </div>
              <mx-price-chart #chart [candles]="candles()" [kind]="kind()" [intraday]="range() === '1D'"
                              [up]="s.change >= 0" [prevClose]="s.prevClose" />
            </section>

            <section class="panel panel-pad">
              <h2>Key numbers</h2>
              <dl class="kv stats">
                <div><dt>Open</dt><dd>{{ s.open | number:'1.2-2' }}</dd></div>
                <div><dt>Day high</dt><dd>{{ s.high | number:'1.2-2' }}</dd></div>
                <div><dt>Day low</dt><dd>{{ s.low | number:'1.2-2' }}</dd></div>
                <div><dt>Previous close</dt><dd>{{ s.prevClose | number:'1.2-2' }}</dd></div>
                <div><dt>52-week high</dt><dd>{{ s.week52High | number:'1.2-2' }}</dd></div>
                <div><dt>52-week low</dt><dd>{{ s.week52Low | number:'1.2-2' }}</dd></div>
                <div><dt>Circuit band ({{ s.circuitPct }}%)</dt><dd>{{ s.circuitLow | number:'1.2-2' }} to {{ s.circuitHigh | number:'1.2-2' }}</dd></div>
                <div><dt>Volume</dt><dd>{{ s.volume | cnum }}</dd></div>
                <div><dt>Turnover</dt><dd>{{ s.turnover | cinr }}</dd></div>
                <div><dt>Market cap</dt><dd>{{ s.marketCap | cinr }}</dd></div>
                <div><dt>Face value</dt><dd>{{ s.faceValue | inr }}</dd></div>
                <div><dt>Listed</dt><dd>{{ s.listedOn ? (s.listedOn | date:'d MMM y') : '-' }}</dd></div>
              </dl>
            </section>

            @if (s.description) {
              <section class="panel panel-pad">
                <h2>About {{ s.name }}</h2>
                <p class="about">{{ s.description }}</p>
                <p class="faint small">Fictional company. Volatility is set to {{ s.volatility.toLowerCase() }} by the exchange admin.</p>
              </section>
            }
          </div>

          <div class="side">
            @if (holding(); as h) {
              <section class="panel panel-pad own">
                <span class="muted small">You own</span>
                <b>{{ h.quantity | qty }} shares, avg {{ h.avgPrice | number:'1.2-2' }}</b>
                <span class="num" [class]="(s.ltp - h.avgPrice) | tone">
                  {{ (s.ltp - h.avgPrice) * h.quantity | signed }} overall
                </span>
              </section>
            }
            <mx-order-ticket [symbol]="s.symbol" [ltp]="s.ltp" [initialSide]="initialSide" (placed)="loadHolding()" />
          </div>
        </div>
      } @else if (notFound()) {
        <div class="empty"><h3>No listed stock called {{ symbol() }}</h3><p><a routerLink="/app/explore">Browse all stocks</a></p></div>
      }
    </div>
  `,
  styles: [`
    .back::before { content: '‹ '; }
    .head { display: flex; align-items: center; gap: 16px; margin: 10px 0 14px; }
    .title { flex: 1; min-width: 0; }
    .tags { display: flex; gap: 6px; margin-top: 6px; }
    .star { border: 1px solid var(--mx-line); background: var(--mx-surface); width: 44px; height: 44px; border-radius: 12px;
      color: var(--mx-faint); cursor: pointer; display: grid; place-items: center; }
    .star.on { color: var(--mx-marigold); border-color: var(--mx-marigold); }
    .star.on mx-icon { fill: var(--mx-marigold); }
    .price-row { display: flex; align-items: baseline; gap: 14px; flex-wrap: wrap; margin-bottom: 18px; }
    .ltp { font-size: clamp(30px, 4vw, 40px); font-weight: 800; letter-spacing: -0.03em; border-radius: 6px; padding: 0 4px; margin-left: -4px; }
    .halt { display: flex; align-items: center; gap: 8px; padding: 10px 14px; border-radius: 10px; background: var(--mx-loss-soft);
      color: var(--mx-loss); margin-bottom: 18px; font-weight: 600; }
    .chart-panel { padding: 12px 12px 6px; }
    .chart-bar { display: flex; justify-content: space-between; gap: 8px; margin-bottom: 8px; flex-wrap: wrap; }
    .stats { margin-top: 14px; }
    .about { margin-top: 10px; max-width: 70ch; }
    .side { position: sticky; top: calc(var(--mx-top) + 50px); display: grid; gap: 14px; }
    .own { display: grid; gap: 2px; }
    @media (max-width: 960px) { .side { position: static; } }
  `],
})
export class StockPage {
  readonly symbol = input.required<string>();

  private api = inject(Api);
  private market = inject(MarketStream);
  private notify = inject(Notify);
  private destroyRef = inject(DestroyRef);
  private chart = viewChild<PriceChart>('chart');

  protected readonly ranges = ['1D', '1M', '6M', '1Y'];
  protected readonly range = signal('1D');
  protected readonly kind = signal<'area' | 'candle'>('area');
  protected readonly stock = signal<StockDetail | null>(null);
  protected readonly candles = signal<Candle[]>([]);
  protected readonly notFound = signal(false);
  protected readonly holding = signal<Holding | null>(null);
  protected readonly watchlists = signal<Watchlist[]>([]);
  protected readonly initialSide = (inject(ActivatedRoute).snapshot.queryParamMap.get('side') === 'SELL' ? 'SELL' : 'BUY') as 'BUY' | 'SELL';

  protected readonly watched = computed(() => this.watchlists().some((w) => this.inList(w)));

  constructor() {
    const symbol$ = toObservable(this.symbol);
    symbol$.pipe(switchMap((sym) => this.api.stock(sym.toUpperCase())), takeUntilDestroyed()).subscribe({
      next: (s) => { this.stock.set(s); this.notFound.set(false); },
      error: () => this.notFound.set(true),
    });
    // live detail for this symbol, every tick
    symbol$.pipe(switchMap((sym) => this.market.symbol(sym.toUpperCase())), takeUntilDestroyed()).subscribe((s) => {
      this.stock.update((cur) => (cur ? { ...cur, ...s, description: cur.description, marketCap: s.ltp * cur.totalShares } : cur));
      this.chart()?.live(s.ltp, Math.floor(Date.now() / 1000));
    });
    effect(() => {
      const sym = this.symbol().toUpperCase();
      const r = this.range();
      this.api.candles(sym, r).subscribe((c) => this.candles.set(c.candles));
    });
    effect(() => { this.symbol(); this.loadHolding(); });
    this.api.watchlists().subscribe((w) => this.watchlists.set(w));
  }

  loadHolding() {
    this.api.holdings().subscribe((r) => this.holding.set(r.holdings.find((h) => h.symbol === this.symbol().toUpperCase()) ?? null));
  }

  protected inList(w: Watchlist) { return w.items.some((i) => i.symbol === this.symbol().toUpperCase()); }

  protected toggleWatch(w: Watchlist) {
    const sym = this.symbol().toUpperCase();
    const call = this.inList(w) ? this.api.removeFromWatchlist(w.id, sym) : this.api.addToWatchlist(w.id, sym);
    const adding = !this.inList(w);
    call.subscribe({
      next: (lists) => { this.watchlists.set(lists); this.notify.ok(adding ? `Added ${sym} to ${w.name}` : `Removed ${sym} from ${w.name}`); },
      error: (e) => this.notify.error(e),
    });
  }
}
