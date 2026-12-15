import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Api } from '../core/api';
import { MarketStream } from '../core/market-stream.service';
import { Movers, StockQuote } from '../core/models';
import { ThemeService } from '../core/theme.service';
import { Avatar, Change, Flash } from '../shared/bits';
import { PctPipe, TonePipe } from '../shared/format';
import { Icon } from '../shared/icon';
import { MarketPill } from '../layout/market-pill';

@Component({
  selector: 'mx-landing',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DecimalPipe, NgTemplateOutlet, Avatar, Change, Flash, PctPipe, TonePipe, Icon, MarketPill],
  template: `
    <header class="bar">
      <a class="brand" routerLink="/"><span class="mark">X</span>MarketX</a>
      <nav class="links" aria-label="Sections">
        <a href="#products" (click)="go($event, 'products')">Products</a>
        <a href="#pricing" (click)="go($event, 'pricing')">Pricing</a>
        <a href="#faq" (click)="go($event, 'faq')">Help</a>
      </nav>
      <span class="spacer"></span>
      <button class="ghost" (click)="theme.toggle()" [attr.aria-label]="theme.dark() ? 'Light theme' : 'Dark theme'">
        <mx-icon [name]="theme.dark() ? 'sun' : 'moon'" />
      </button>
      <a class="ghost text" routerLink="/login">Log in</a>
      <a class="solid" routerLink="/signup">Open an account</a>
    </header>

    <section class="hero">
      <div class="pitch">
        <h1>Invest in stocks and IPOs at the price you see.</h1>
        <p>Live prices on every stock, every charge shown before you buy, and an update the moment your order fills.
          Open your account in a few minutes.</p>
        <div class="cta">
          <a class="solid big" routerLink="/signup">Open a free account</a>
          <a class="outline big" routerLink="/login">Log in</a>
        </div>
        <dl class="facts">
          <div><dt>₹0</dt><dd>account opening</dd></div>
          <div><dt>₹20</dt><dd>maximum brokerage per order</dd></div>
          <div><dt>₹0</dt><dd>to apply for an IPO</dd></div>
        </dl>
      </div>

      <div class="board" aria-label="Live market board">
        <div class="board-head">
          <b>Markets today</b>
          <mx-market-pill />
        </div>
        <div class="tiles">
          @if (board().length) {
            @for (s of board(); track s.symbol) {
              <a class="tile" [routerLink]="['/login']" [queryParams]="{ next: '/app/stock/' + s.symbol }">
                <span class="sym">{{ s.symbol }}</span>
                <span class="px num" [mxFlash]="s.ltp">{{ s.ltp | number:'1.2-2' }}</span>
                <span class="ch num" [class]="s.change | tone">{{ s.changePct | pct }}</span>
              </a>
            }
          } @else {
            @for (i of placeholders; track i) { <span class="tile ghosted"></span> }
          }
        </div>
      </div>
    </section>

    <section id="products" class="products">
      <h2>One account for everything you invest in</h2>
      <div class="cols">
        <div>
          <mx-icon name="chart" [size]="26" />
          <h3>Stocks</h3>
          <p>Search, compare and buy listed companies. Charts from one day to one year, with live prices while the market is open.</p>
          <a routerLink="/signup">Start investing</a>
        </div>
        <div>
          <mx-icon name="ipo" [size]="26" />
          <h3>IPOs</h3>
          <p>Apply in lots at the price band or cut-off. Money is only blocked, never debited, until allotment day.</p>
          <a routerLink="/signup">See open IPOs</a>
        </div>
        <div>
          <mx-icon name="portfolio" [size]="26" />
          <h3>Portfolio and watchlists</h3>
          <p>Track returns, today's P&amp;L and sector split as prices move. Keep up to five watchlists of the stocks you follow.</p>
          <a routerLink="/signup">Build your watchlist</a>
        </div>
      </div>
    </section>

    <section class="how">
      <h2>What happens when you press Buy</h2>
      <ol>
        <li><b>Checked</b><span>Market open, stock tradable and the price inside today's circuit limits.</span></li>
        <li><b>Money blocked</b><span>Your wallet reserves the order value plus a small buffer, so you never overspend.</span></li>
        <li><b>Filled</b><span>The order executes at the live market price.</span></li>
        <li><b>Settled</b><span>The exact amount is debited, the rest released, and the shares appear in your portfolio.</span></li>
      </ol>
    </section>

    @if (movers(); as m) {
      <section class="movers">
        <div>
          <h2>Top gainers</h2>
          @for (s of m.gainers; track s.symbol) { <ng-container *ngTemplateOutlet="row; context: { $implicit: s }" /> }
        </div>
        <div>
          <h2>Top losers</h2>
          @for (s of m.losers; track s.symbol) { <ng-container *ngTemplateOutlet="row; context: { $implicit: s }" /> }
        </div>
      </section>
    }
    <ng-template #row let-s>
      <div class="mrow">
        <mx-avatar [symbol]="s.symbol" [color]="s.logoColor" [size]="32" />
        <span class="mname"><b>{{ s.name }}</b><small>{{ s.symbol }}</small></span>
        <span class="num">{{ live(s.symbol, s.ltp) | number:'1.2-2' }}</span>
        <mx-change [change]="s.change" [pct]="s.changePct" [showAbs]="false" />
      </div>
    </ng-template>

    <section id="pricing" class="pricing">
      <div class="pricing-head">
        <h2>Pricing</h2>
        <p>The order screen shows each of these, in rupees, before you confirm.</p>
      </div>
      <table>
        <tbody>
          <tr><th>Account opening and maintenance</th><td>Free</td></tr>
          <tr><th>Brokerage</th><td>0.1% of order value or ₹20, whichever is lower</td></tr>
          <tr><th>Securities transaction tax (STT)</th><td>0.1% on buy and sell</td></tr>
          <tr><th>Exchange transaction charge</th><td>0.003% of order value</td></tr>
          <tr><th>GST</th><td>18% on brokerage and exchange charges</td></tr>
          <tr><th>Stamp duty</th><td>0.015% on buy orders</td></tr>
          <tr><th>IPO applications</th><td>Free</td></tr>
        </tbody>
      </table>
    </section>

    <section id="faq" class="faq">
      <h2>Questions people ask first</h2>
      <details>
        <summary>What do I need to open an account?</summary>
        <p>An email address, a mobile number and your PAN. You must be 18 or older. PAN verification usually takes under a minute.</p>
      </details>
      <details>
        <summary>When can I trade?</summary>
        <p>While the market is open. The status at the top of every screen shows whether it is open right now.</p>
      </details>
      <details>
        <summary>How does IPO allotment work?</summary>
        <p>When bids exceed the shares on offer, lots are allotted by lottery. Allotted shares are paid for from the blocked amount, and the rest is released to your wallet.</p>
      </details>
      <details>
        <summary>Where do I find my contract notes?</summary>
        <p>Under Orders, in the Contract notes tab, after the market closes for the day. Each note lists your trades and every charge.</p>
      </details>
    </section>

    <footer class="foot">
      <div class="foot-brand">
        <a class="brand" routerLink="/"><span class="mark">X</span>MarketX</a>
        <p>Stocks and IPOs in one account, with every charge shown up front.</p>
      </div>
      <div>
        <h4>Invest</h4>
        <a routerLink="/signup">Stocks</a>
        <a routerLink="/signup">IPOs</a>
        <a href="#pricing" (click)="go($event, 'pricing')">Pricing</a>
      </div>
      <div>
        <h4>Account</h4>
        <a routerLink="/signup">Open an account</a>
        <a routerLink="/login">Log in</a>
        <a href="#faq" (click)="go($event, 'faq')">Help</a>
      </div>
      <p class="legal">© 2026 MarketX. Charts by TradingView Lightweight Charts.</p>
    </footer>
  `,
  styles: [`
    :host { display: block; max-width: 1200px; margin: 0 auto; padding: 0 24px; }
    .bar { display: flex; align-items: center; gap: 8px; height: 72px; }
    .brand { display: flex; align-items: center; gap: 10px; font-weight: 800; font-size: 20px; color: var(--mx-ink); text-decoration: none; letter-spacing: -0.02em; }
    .mark { width: 32px; height: 32px; border-radius: 9px; background: var(--mx-indigo); color: #fff; display: grid; place-items: center;
      font-size: 18px; box-shadow: inset 0 -3px 0 var(--mx-marigold); }
    :host-context(html.dark) .mark { color: #0d1221; }
    .links { display: flex; gap: 4px; margin-left: 28px; }
    .links a { color: var(--mx-muted); font-weight: 600; padding: 8px 12px; border-radius: 8px; text-decoration: none; }
    .links a:hover { color: var(--mx-ink); background: var(--mx-raised); }
    .spacer { flex: 1; }
    .ghost { border: 0; background: transparent; color: var(--mx-muted); padding: 8px; border-radius: 10px; cursor: pointer; display: grid; }
    .ghost.text { font-weight: 650; padding: 8px 14px; color: var(--mx-ink); text-decoration: none; }
    .solid, .outline { display: inline-flex; align-items: center; justify-content: center; border-radius: 10px; font-weight: 700;
      padding: 9px 16px; text-decoration: none !important; }
    .solid { background: var(--mx-indigo); color: #fff; }
    :host-context(html.dark) .solid { color: #0d1221; }
    .outline { border: 1.5px solid var(--mx-line-strong); color: var(--mx-ink); }
    .big { padding: 13px 22px; font-size: 15.5px; }

    .hero { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.05fr); gap: 56px; align-items: center; padding: 40px 0 72px; }
    h1 { font-size: clamp(34px, 4.4vw, 52px); line-height: 1.06; font-weight: 800; letter-spacing: -0.035em; max-width: 15ch; }
    .pitch > p { margin-top: 18px; font-size: 17px; color: var(--mx-muted); max-width: 48ch; }
    .cta { display: flex; gap: 12px; margin-top: 28px; flex-wrap: wrap; }
    .facts { display: flex; gap: 32px; margin: 36px 0 0; padding-top: 22px; border-top: 1px solid var(--mx-line); flex-wrap: wrap; }
    .facts div { display: grid; gap: 2px; align-content: start; }
    .facts dt { font-size: 24px; font-weight: 800; letter-spacing: -0.02em; font-variant-numeric: tabular-nums; }
    .facts dd { margin: 0; font-size: 13.5px; color: var(--mx-muted); max-width: 16ch; }

    .board { background: var(--mx-surface); border: 1px solid var(--mx-line); border-radius: 18px; padding: 16px; }
    .board-head { display: flex; justify-content: space-between; align-items: center; padding: 2px 4px 12px; }
    .tiles { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
    .tile { display: grid; gap: 2px; padding: 12px 14px; border-radius: 12px; background: var(--mx-raised); color: var(--mx-ink);
      text-decoration: none !important; min-height: 78px; }
    .tile:hover { outline: 1.5px solid var(--mx-indigo); }
    .tile.ghosted { opacity: .5; }
    .sym { font-size: 12.5px; font-weight: 750; color: var(--mx-muted); }
    .px { font-size: 20px; font-weight: 750; letter-spacing: -0.01em; border-radius: 4px; }
    .ch { font-size: 13px; font-weight: 700; }

    section h2 { font-size: 26px; letter-spacing: -0.02em; }
    .products { padding: 56px 0; border-top: 1px solid var(--mx-line); }
    .products .cols { display: grid; grid-template-columns: repeat(3, 1fr); margin-top: 28px; }
    .products .cols > div { padding: 4px 28px 4px 0; display: grid; gap: 10px; align-content: start; color: var(--mx-indigo-ink); }
    .products .cols > div + div { padding-left: 28px; border-left: 1px solid var(--mx-line); }
    .products h3 { font-size: 18px; color: var(--mx-ink); margin: 4px 0 0; }
    .products p { color: var(--mx-muted); font-size: 15px; max-width: 34ch; }
    .products a { font-weight: 700; color: var(--mx-indigo-ink); }

    .how { padding: 24px 0 56px; border-top: 1px solid var(--mx-line); }
    .how h2 { margin: 28px 0 22px; }
    .how ol { list-style: none; counter-reset: step; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(4, 1fr); gap: 0; }
    .how li { counter-increment: step; padding: 0 22px 0 0; display: grid; gap: 6px; align-content: start; position: relative; }
    .how li::before { content: counter(step); width: 30px; height: 30px; border-radius: 50%; border: 1.5px solid var(--mx-indigo);
      color: var(--mx-indigo-ink); display: grid; place-items: center; font-weight: 750; font-size: 14px; margin-bottom: 8px; }
    .how li:not(:last-child)::after { content: ''; position: absolute; top: 15px; left: 38px; right: 8px; height: 1.5px; background: var(--mx-line-strong); }
    .how li span { color: var(--mx-muted); font-size: 14.5px; max-width: 30ch; }

    .movers { display: grid; grid-template-columns: 1fr 1fr; gap: 40px; padding-bottom: 56px; }
    .movers h2 { margin-bottom: 10px; font-size: 20px; }
    .mrow { display: grid; grid-template-columns: auto 1fr auto auto; gap: 12px; align-items: center; padding: 10px 0; border-bottom: 1px solid var(--mx-line); }
    .mname small { display: block; color: var(--mx-muted); font-size: 12.5px; }

    .pricing { display: grid; grid-template-columns: minmax(0, 0.8fr) minmax(0, 1.2fr); gap: 48px; padding: 56px 0; border-top: 1px solid var(--mx-line); }
    .pricing-head p { color: var(--mx-muted); margin-top: 10px; max-width: 32ch; }
    .pricing table { width: 100%; border-collapse: collapse; font-size: 15px; }
    .pricing th { text-align: left; font-weight: 600; padding: 14px 16px 14px 0; border-bottom: 1px solid var(--mx-line); }
    .pricing td { text-align: right; color: var(--mx-muted); padding: 14px 0; border-bottom: 1px solid var(--mx-line); }
    .pricing tr:first-child th, .pricing tr:first-child td { border-top: 1px solid var(--mx-line); }

    .faq { padding: 56px 0; border-top: 1px solid var(--mx-line); max-width: 760px; }
    .faq h2 { margin-bottom: 18px; }
    .faq details { border-bottom: 1px solid var(--mx-line); }
    .faq summary { cursor: pointer; padding: 16px 0; font-weight: 650; font-size: 16px; list-style: none; display: flex; justify-content: space-between; gap: 16px; }
    .faq summary::-webkit-details-marker { display: none; }
    .faq summary::after { content: '+'; color: var(--mx-muted); font-weight: 500; font-size: 20px; line-height: 1; }
    .faq details[open] summary::after { content: '\\2212'; }
    .faq details p { color: var(--mx-muted); padding: 0 0 16px; max-width: 64ch; }

    .foot { display: grid; grid-template-columns: 2fr 1fr 1fr; gap: 32px; padding: 40px 0 32px; border-top: 1px solid var(--mx-line); }
    .foot-brand p { color: var(--mx-muted); font-size: 14px; margin-top: 10px; max-width: 34ch; }
    .foot h4 { font-size: 13px; color: var(--mx-muted); font-weight: 700; margin: 4px 0 10px; }
    .foot > div:not(.foot-brand) { display: grid; gap: 8px; align-content: start; }
    .foot > div a:not(.brand) { color: var(--mx-ink); text-decoration: none; font-size: 14.5px; }
    .foot > div a:not(.brand):hover { color: var(--mx-indigo-ink); }
    .legal { grid-column: 1 / -1; color: var(--mx-faint); font-size: 13px; padding-top: 20px; border-top: 1px solid var(--mx-line); }

    @media (max-width: 900px) {
      :host { padding: 0 16px; }
      .links, .ghost.text { display: none; }
      .hero { grid-template-columns: 1fr; gap: 28px; padding-top: 20px; }
      .products .cols { grid-template-columns: 1fr; gap: 28px; }
      .products .cols > div + div { padding-left: 0; border-left: 0; }
      .how ol { grid-template-columns: 1fr 1fr; gap: 24px; }
      .how li::after { display: none; }
      .movers, .pricing { grid-template-columns: 1fr; gap: 20px; }
      .pricing td { text-align: left; }
      .foot { grid-template-columns: 1fr 1fr; }
      .foot-brand { grid-column: 1 / -1; }
    }
    @media (max-width: 520px) { .tiles { grid-template-columns: repeat(2, minmax(0, 1fr)); } .facts { gap: 20px; } }
  `],
})
export class Landing implements OnInit {
  protected readonly theme = inject(ThemeService);
  private market = inject(MarketStream);
  private api = inject(Api);
  protected readonly movers = signal<Movers | null>(null);
  private stocks = signal<StockQuote[]>([]);
  protected readonly placeholders = Array.from({ length: 12 }, (_, i) => i);

  /** 12 stocks with live prices layered on top of the REST snapshot. */
  protected readonly board = computed(() => {
    const ticks = this.market.ticks();
    return this.stocks().slice(0, 12).map((s) => {
      const t = ticks[s.symbol];
      return t ? { ...s, ltp: t.p, change: t.c, changePct: t.cp } : s;
    });
  });

  ngOnInit() {
    this.api.stocks({ sort: 'volume', dir: 'desc', size: 12 }).subscribe((p) => this.stocks.set(p.content));
    this.api.movers(4).subscribe((m) => this.movers.set(m));
  }

  /** Smooth-scrolls to a section without changing the route. */
  protected go(e: Event, id: string) {
    e.preventDefault();
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  protected live(symbol: string, fallback: number) {
    return this.market.ticks()[symbol]?.p ?? fallback;
  }
}