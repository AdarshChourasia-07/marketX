import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { MarketStream } from '../core/market-stream.service';
import { StockQuote } from '../core/models';
import { Avatar, Change, DayRange, Flash } from '../shared/bits';
import { FORMAT } from '../shared/format';
import { Icon } from '../shared/icon';

type SortKey = 'name' | 'ltp' | 'changePct' | 'volume';

@Component({
  selector: 'mx-explore',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DecimalPipe, Avatar, Change, DayRange, Flash, Icon, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Explore</h1>
          <p>{{ rows().length }} stocks. Prices update every second while the market is open.</p>
        </div>
        <label class="filter">
          <mx-icon name="search" [size]="18" />
          <input type="search" placeholder="Filter by name or symbol" [value]="q()" (input)="q.set($any($event.target).value)" />
        </label>
      </div>

      <div class="chips sectors">
        <button class="chip" [class.on]="!sector()" (click)="sector.set('')">All sectors</button>
        @for (s of sectors(); track s) {
          <button class="chip" [class.on]="sector() === s" (click)="sector.set(s)">{{ sectorName(s) }}</button>
        }
      </div>

      <section class="panel">
        <div class="table-wrap">
          <table class="grid">
            <thead>
              <tr>
                <th class="sortable" (click)="sortBy('name')">Company {{ arrow('name') }}</th>
                <th class="sortable r" (click)="sortBy('ltp')">Price {{ arrow('ltp') }}</th>
                <th class="sortable r" (click)="sortBy('changePct')">Today {{ arrow('changePct') }}</th>
                <th class="hide-md">Day range</th>
                <th class="sortable r hide-md" (click)="sortBy('volume')">Volume {{ arrow('volume') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (s of rows(); track s.symbol) {
                <tr class="link" (click)="open(s.symbol)" (keydown.enter)="open(s.symbol)" tabindex="0">
                  <td>
                    <span class="co">
                      <mx-avatar [symbol]="s.symbol" [color]="s.logoColor" />
                      <span><b>{{ s.name }}</b><small>{{ s.symbol }} @if (s.status === 'HALTED') { <span class="badge bad">Halted</span> }</small></span>
                    </span>
                  </td>
                  <td class="r"><span class="px" [mxFlash]="s.ltp">{{ s.ltp | number:'1.2-2' }}</span></td>
                  <td class="r"><mx-change [change]="s.change" [pct]="s.changePct" /></td>
                  <td class="hide-md">
                    <span class="range"><small class="num">{{ s.low | number:'1.2-2' }}</small>
                    <mx-range [low]="s.low" [high]="s.high" [value]="s.ltp" />
                    <small class="num">{{ s.high | number:'1.2-2' }}</small></span>
                  </td>
                  <td class="r hide-md">{{ s.volume | cnum }}</td>
                </tr>
              } @empty {
                <tr><td colspan="5"><p class="empty">No stocks match "{{ q() }}".</p></td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>
  `,
  styles: [`
    .filter { display: flex; align-items: center; gap: 8px; background: var(--mx-surface); border: 1px solid var(--mx-line);
      border-radius: 10px; padding: 0 12px; color: var(--mx-faint); width: min(320px, 100%); }
    .filter input { border: 0; outline: 0; background: transparent; font: inherit; color: var(--mx-ink); height: 40px; width: 100%; }
    .sectors { margin-bottom: 16px; }
    .co { display: flex; align-items: center; gap: 12px; }
    .co small { display: flex; gap: 6px; align-items: center; color: var(--mx-muted); font-size: 12.5px; }
    .px { font-weight: 750; padding: 2px 4px; border-radius: 4px; }
    .range { display: inline-flex; align-items: center; gap: 10px; color: var(--mx-faint); }
    @media (max-width: 760px) { .hide-md { display: none; } }
  `],
})
export class Explore implements OnInit {
  private api = inject(Api);
  private market = inject(MarketStream);
  private router = inject(Router);

  private base = signal<StockQuote[]>([]);
  protected readonly sectors = signal<string[]>([]);
  protected readonly q = signal('');
  protected readonly sector = signal('');
  protected readonly sort = signal<SortKey>('name');
  protected readonly dir = signal<1 | -1>(1);

  protected readonly rows = computed(() => {
    const ticks = this.market.ticks();
    const q = this.q().trim().toUpperCase();
    const sector = this.sector();
    const key = this.sort();
    const dir = this.dir();
    return this.base()
      .map((s) => {
        const t = ticks[s.symbol];
        return t ? { ...s, ltp: t.p, change: t.c, changePct: t.cp, high: t.h, low: t.l, volume: t.v } : s;
      })
      .filter((s) => (!q || s.symbol.includes(q) || s.name.toUpperCase().includes(q)) && (!sector || s.sector === sector))
      .sort((a, b) => {
        const x = a[key], y = b[key];
        return (typeof x === 'string' ? x.localeCompare(y as string) : (x as number) - (y as number)) * dir;
      });
  });

  ngOnInit() {
    this.api.stocks({ size: 100 }).subscribe((p) => this.base.set(p.content));
    this.api.sectors().subscribe((s) => this.sectors.set(s));
  }

  protected sortBy(k: SortKey) {
    if (this.sort() === k) this.dir.set(this.dir() === 1 ? -1 : 1);
    else { this.sort.set(k); this.dir.set(k === 'name' ? 1 : -1); }
  }

  protected arrow(k: SortKey) { return this.sort() === k ? (this.dir() === 1 ? '↑' : '↓') : ''; }

  protected sectorName(s: string) {
    const names: Record<string, string> = { IT: 'IT', FMCG: 'FMCG' };
    return names[s] ?? s.charAt(0) + s.slice(1).toLowerCase();
  }

  protected open(symbol: string) { this.router.navigate(['/app/stock', symbol]); }
}
