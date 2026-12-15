import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MarketStream } from '../core/market-stream.service';

/** Market open / closed indicator with a live dot. */
@Component({
  selector: 'mx-market-pill',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="pill" [class.open]="open()" [title]="title()">
      <span class="dot"></span>{{ text() }}
    </span>`,
  styles: [`
    .pill { display: inline-flex; align-items: center; gap: 8px; font-size: 13px; font-weight: 650; color: var(--mx-muted);
      padding: 5px 12px; border-radius: 999px; border: 1px solid var(--mx-line); background: var(--mx-surface); white-space: nowrap; }
    .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--mx-faint); }
    .open { color: var(--mx-gain); }
    .open .dot { background: var(--mx-gain); box-shadow: 0 0 0 0 var(--mx-gain); animation: beat 2s infinite; }
    @keyframes beat { 0% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--mx-gain) 60%, transparent); }
      100% { box-shadow: 0 0 0 7px transparent; } }
  `],
})
export class MarketPill {
  private market = inject(MarketStream);
  protected readonly open = computed(() => this.market.status()?.status === 'OPEN');
  protected readonly text = computed(() => {
    const s = this.market.status();
    if (!s) return 'Connecting';
    if (s.status === 'OPEN') return 'Market open';
    if (s.status === 'PRE_OPEN') return 'Pre-open';
    return 'Market closed';
  });
  protected readonly title = computed(() => {
    const s = this.market.status();
    if (!s) return '';
    const mode = s.mode === 'ALWAYS_OPEN' ? '24x7 session' : 'NSE hours, 09:15 to 15:30 IST';
    return `${mode}. Trade date ${s.tradeDate}.`;
  });
}
