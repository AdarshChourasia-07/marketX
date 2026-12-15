import { ChangeDetectionStrategy, Component, Directive, ElementRef, computed, effect, inject, input } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FORMAT } from './format';

/** Briefly tints the element green or red when the bound number goes up or down. */
@Directive({ selector: '[mxFlash]' })
export class Flash {
  readonly mxFlash = input<number | null | undefined>();
  private el = inject(ElementRef<HTMLElement>);
  private last: number | null | undefined;
  private timer: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    effect(() => {
      const v = this.mxFlash();
      const prev = this.last;
      this.last = v;
      if (prev === undefined || prev === null || v === null || v === undefined || v === prev) return;
      const node = this.el.nativeElement;
      node.classList.remove('flash-up', 'flash-down');
      void node.offsetWidth; // restart the animation
      node.classList.add(v > prev ? 'flash-up' : 'flash-down');
      clearTimeout(this.timer);
      this.timer = setTimeout(() => node.classList.remove('flash-up', 'flash-down'), 950);
    });
  }
}

/** Two-letter mark in the company's colour. */
@Component({
  selector: 'mx-avatar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `{{ letters() }}`,
  host: { '[style.--c]': 'color() || "#1e2a78"', '[style.width.px]': 'size()', '[style.height.px]': 'size()', '[style.font-size.px]': 'size() * 0.36' },
  styles: [`:host { display: inline-grid; place-items: center; flex: none; border-radius: 9px; font-weight: 800;
    color: var(--c); background: color-mix(in srgb, var(--c) 14%, transparent); letter-spacing: -0.02em; }`],
})
export class Avatar {
  readonly symbol = input.required<string>();
  readonly color = input<string | null | undefined>();
  readonly size = input(34);
  protected readonly letters = computed(() => this.symbol().slice(0, 2));
}

/** "+18.20 (+1.27%)" in gain/loss colour with an arrow. */
@Component({
  selector: 'mx-change',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [...FORMAT, DecimalPipe],
  template: `
    <span [class]="change() | tone">
      {{ arrow() }} {{ showAbs() ? (abs() | number:'1.2-2') + ' ' : '' }}({{ pct() | pct }})
    </span>`,
  styles: [':host { font-weight: 650; font-variant-numeric: tabular-nums; white-space: nowrap; }'],
})
export class Change {
  readonly change = input<number | null | undefined>(0);
  readonly pct = input<number | null | undefined>(0);
  readonly showAbs = input(true);
  protected readonly abs = computed(() => Math.abs(Number(this.change() ?? 0)));
  protected readonly arrow = computed(() => { const c = Number(this.change() ?? 0); return c > 0 ? '▲' : c < 0 ? '▼' : ''; });
}

/** Where the price sits between today's low and high. */
@Component({
  selector: 'mx-range',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="track"><span class="dot" [style.left.%]="pos()"></span></span>`,
  styles: [`:host { display: inline-block; width: 90px; }
    .track { display: block; position: relative; height: 4px; border-radius: 2px; background: var(--mx-line-strong); }
    .dot { position: absolute; top: -3px; width: 10px; height: 10px; margin-left: -5px; border-radius: 50%;
      background: var(--mx-indigo); border: 2px solid var(--mx-surface); }`],
})
export class DayRange {
  readonly low = input(0);
  readonly high = input(0);
  readonly value = input(0);
  protected readonly pos = computed(() => {
    const span = this.high() - this.low();
    return span <= 0 ? 50 : Math.max(0, Math.min(100, ((this.value() - this.low()) / span) * 100));
  });
}

export function statusTone(status: string): string {
  switch (status) {
    case 'EXECUTED': case 'VERIFIED': case 'ALLOTTED': case 'LISTED': case 'SUCCESS': case 'ACTIVE': case 'OPEN': return 'ok';
    case 'REJECTED': case 'FAILED': case 'NOT_ALLOTTED': case 'LOCKED': case 'HALTED': case 'CANCELLED': case 'INELIGIBLE': return 'bad';
    case 'PLACED': case 'RESERVED': case 'SUBMITTED': case 'UPCOMING': case 'RUNNING': case 'PRE_OPEN': return 'warn';
    default: return 'info';
  }
}

export function label(status: string): string {
  const s = status.replace(/_/g, ' ').toLowerCase();
  return s.charAt(0).toUpperCase() + s.slice(1);
}

@Component({
  selector: 'mx-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="badge" [class]="'badge ' + tone()">{{ text() }}</span>`,
})
export class Status {
  readonly value = input.required<string>();
  protected readonly tone = computed(() => statusTone(this.value()));
  protected readonly text = computed(() => label(this.value()));
}
