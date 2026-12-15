import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, afterNextRender, effect, inject, input, viewChild } from '@angular/core';
import {
  AreaSeries, CandlestickSeries, ColorType, HistogramSeries, IChartApi, ISeriesApi, LineStyle, SeriesType, UTCTimestamp, createChart,
} from 'lightweight-charts';
import { ThemeService } from '../core/theme.service';
import { Candle } from '../core/models';

/** IST is UTC+5:30; lightweight-charts shows UTC, so intraday times are shifted for display. */
export const IST_OFFSET = 19800;

/**
 * Price chart (TradingView Lightweight Charts). Area or candles, with volume bars underneath.
 * The parent passes the candles and calls live() with each new price for the 1D view.
 */
@Component({
  selector: 'mx-price-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<div #host class="host"></div>`,
  styles: [':host { display: block; } .host { width: 100%; height: 340px; } @media (max-width: 700px) { .host { height: 260px; } }'],
})
export class PriceChart implements OnDestroy {
  readonly candles = input<Candle[]>([]);
  readonly kind = input<'area' | 'candle'>('area');
  readonly intraday = input(true);
  readonly up = input(true);
  readonly prevClose = input<number | null>(null);

  private host = viewChild.required<ElementRef<HTMLDivElement>>('host');
  private theme = inject(ThemeService);
  private chart: IChartApi | null = null;
  private price: ISeriesApi<SeriesType> | null = null;
  private volume: ISeriesApi<'Histogram'> | null = null;
  private last: Candle | null = null;

  constructor() {
    afterNextRender(() => {
      this.build();
      this.render();
    });
    effect(() => {
      // re-render on data, type or theme changes
      this.candles(); this.kind(); this.up(); this.theme.dark(); this.prevClose();
      if (this.chart) this.render();
    });
  }

  private colors() {
    const css = getComputedStyle(document.documentElement);
    const v = (n: string) => css.getPropertyValue(n).trim();
    return { gain: v('--mx-gain'), loss: v('--mx-loss'), text: v('--mx-muted'), line: v('--mx-line'), faint: v('--mx-faint') };
  }

  private build() {
    const c = this.colors();
    this.chart = createChart(this.host().nativeElement, {
      autoSize: true,
      layout: { background: { type: ColorType.Solid, color: 'transparent' }, textColor: c.text, fontFamily: 'Manrope Variable, sans-serif' },
      grid: { vertLines: { visible: false }, horzLines: { color: c.line } },
      rightPriceScale: { borderVisible: false, scaleMargins: { top: 0.1, bottom: 0.22 } },
      timeScale: { borderVisible: false, timeVisible: true, secondsVisible: false },
      crosshair: { vertLine: { labelBackgroundColor: '#1e2a78' }, horzLine: { labelBackgroundColor: '#1e2a78' } },
      handleScale: { axisPressedMouseMove: false },
    });
  }

  private time(t: number) { return (this.intraday() ? t + IST_OFFSET : t) as UTCTimestamp; }

  private render() {
    if (!this.chart) return;
    const c = this.colors();
    const tone = this.up() ? c.gain : c.loss;
    this.chart.applyOptions({ layout: { textColor: c.text }, grid: { horzLines: { color: c.line } } });
    if (this.price) this.chart.removeSeries(this.price);
    if (this.volume) this.chart.removeSeries(this.volume);

    const data = this.candles();
    if (this.kind() === 'candle') {
      this.price = this.chart.addSeries(CandlestickSeries, {
        upColor: c.gain, downColor: c.loss, borderVisible: false, wickUpColor: c.gain, wickDownColor: c.loss,
      });
      this.price.setData(data.map((d) => ({ time: this.time(d.t), open: d.o, high: d.h, low: d.l, close: d.c })));
    } else {
      this.price = this.chart.addSeries(AreaSeries, {
        lineColor: tone, lineWidth: 2, topColor: tone + '33', bottomColor: tone + '00', priceLineVisible: true,
      });
      this.price.setData(data.map((d) => ({ time: this.time(d.t), value: d.c })));
    }
    const prev = this.prevClose();
    if (prev && this.intraday()) {
      this.price.createPriceLine({ price: prev, color: c.faint, lineWidth: 1, lineStyle: LineStyle.Dashed, axisLabelVisible: false, title: 'Prev close' });
    }
    this.volume = this.chart.addSeries(HistogramSeries, { priceScaleId: 'vol', priceFormat: { type: 'volume' }, color: c.faint + '55' });
    this.chart.priceScale('vol').applyOptions({ scaleMargins: { top: 0.82, bottom: 0 } });
    this.volume.setData(data.map((d) => ({ time: this.time(d.t), value: d.v, color: (d.c >= d.o ? c.gain : c.loss) + '55' })));
    this.last = data.length ? { ...data[data.length - 1] } : null;
    this.chart.timeScale().fitContent();
  }

  /** Feed a live price (1D view): extends the current one-minute bar or starts the next one. */
  live(price: number, epochSeconds: number) {
    if (!this.chart || !this.price || !this.intraday()) return;
    const bucket = Math.floor(epochSeconds / 60) * 60;
    if (!this.last || bucket > this.last.t) {
      this.last = { t: bucket, o: price, h: price, l: price, c: price, v: 0 };
    } else if (bucket === this.last.t) {
      this.last = { ...this.last, h: Math.max(this.last.h, price), l: Math.min(this.last.l, price), c: price };
    } else {
      return;
    }
    const t = this.time(this.last.t);
    if (this.kind() === 'candle') {
      this.price.update({ time: t, open: this.last.o, high: this.last.h, low: this.last.l, close: this.last.c });
    } else {
      this.price.update({ time: t, value: this.last.c });
    }
  }

  ngOnDestroy() {
    this.chart?.remove();
    this.chart = null;
  }
}
