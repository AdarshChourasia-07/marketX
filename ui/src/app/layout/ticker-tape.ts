import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MarketStream } from '../core/market-stream.service';
import { PctPipe, TonePipe } from '../shared/format';

/** The running tape of every listed stock. Pauses on hover; static (scrollable) when motion is reduced. */
@Component({
  selector: 'mx-ticker-tape',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DecimalPipe, PctPipe, TonePipe],
  template: `
    @if (items().length) {
      <div class="tape" aria-label="Live prices">
        <div class="run">
          @for (pass of [0, 1]; track pass) {
            @for (t of items(); track t.s) {
              <a class="item" [routerLink]="['/app/stock', t.s]" [attr.tabindex]="pass ? -1 : 0" [attr.aria-hidden]="pass ? true : null">
                <b>{{ t.s }}</b>
                <span class="num">{{ t.p | number:'1.2-2' }}</span>
                <span class="num" [class]="t.c | tone">{{ t.cp | pct }}</span>
              </a>
            }
          }
        </div>
      </div>
    }`,
  styles: [`
    .tape { overflow: hidden; border-bottom: 1px solid var(--mx-line); background: var(--mx-surface); height: 34px;
      mask-image: linear-gradient(90deg, transparent, #000 40px, #000 calc(100% - 40px), transparent); }
    .run { display: flex; width: max-content; animation: run 90s linear infinite; }
    .tape:hover .run { animation-play-state: paused; }
    .item { display: inline-flex; align-items: center; gap: 8px; padding: 0 18px; height: 34px; font-size: 13px;
      color: var(--mx-ink); border-right: 1px solid var(--mx-line); text-decoration: none; }
    .item b { font-weight: 750; }
    .item:hover { background: var(--mx-raised); }
    @keyframes run { from { transform: translateX(0); } to { transform: translateX(-50%); } }
    @media (prefers-reduced-motion: reduce) { .tape { overflow-x: auto; } .run { animation: none; } }
  `],
})
export class TickerTape {
  private market = inject(MarketStream);
  protected readonly items = computed(() => Object.values(this.market.ticks()).sort((a, b) => a.s.localeCompare(b.s)));
}
