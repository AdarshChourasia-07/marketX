import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Api } from '../../core/api';
import { Holiday, MarketStatus } from '../../core/models';
import { MarketStream } from '../../core/market-stream.service';
import { Notify } from '../../core/notify.service';
import { Status } from '../../shared/bits';

@Component({
  selector: 'mx-admin-market',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, Status],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>Market control</h1><p>The simulator ticks every second while the market is open.</p></div></div>
      <div class="grid-2">
        <section class="panel panel-pad state">
          <span class="muted">Right now</span>
          <div class="big"><mx-status [value]="status()?.status ?? '…'" /><span>{{ status()?.tradeDate | date:'EEE d MMM y' }}</span></div>
          <dl class="kv">
            <div><dt>Mode</dt><dd>{{ status()?.mode === 'ALWAYS_OPEN' ? 'Always open (demo)' : 'Real hours, 09:15 to 15:30 IST' }}</dd></div>
            <div><dt>Override</dt><dd>{{ status()?.override ?? 'NONE' }}</dd></div>
            <div><dt>Server time</dt><dd>{{ status()?.serverTime | date:'HH:mm:ss' }}</dd></div>
          </dl>
          <p class="muted small">Mode is set by MARKET_MODE in your .env file.</p>
        </section>
        <section class="panel panel-pad acts">
          <h2>Actions</h2>
          <button class="act" (click)="run('force-open')"><b>Force open</b><span>Start trading now, whatever the clock says.</span></button>
          <button class="act" (click)="run('force-close')"><b>Force close</b><span>Stop trading. Pending orders are rejected with MARKET_CLOSED.</span></button>
          <button class="act" (click)="run('clear-override')"><b>Back to schedule</b><span>Remove the override and follow the mode.</span></button>
          <button class="act" (click)="run('eod')"><b>Run end of day</b><span>Save daily prices and trigger the bhavcopy and contract-note jobs.</span></button>
        </section>
      </div>
      <section class="panel hol">
        <div class="panel-head"><h2>Holidays</h2>
          <form class="add" (submit)="$event.preventDefault(); add(d.value, n.value); d.value = ''; n.value = ''">
            <input #d type="date" required /><input #n placeholder="Name" required /><button class="chip on">Add</button></form></div>
        <table class="grid"><tbody>
          @for (h of holidays(); track h.date) {
            <tr><td>{{ h.date | date:'EEE d MMM y' }}</td><td>{{ h.name }}</td><td class="r"><button class="chip" (click)="remove(h)">Remove</button></td></tr>
          } @empty { <tr><td class="muted">No holidays.</td></tr> }
        </tbody></table>
        <p class="muted small pad">Holidays only matter in real-hours mode.</p>
      </section>
    </div>`,
  styles: [`
    .state { display: grid; gap: 12px; } .big { display: flex; align-items: center; gap: 14px; font-size: 20px; font-weight: 700; }
    .acts { display: grid; gap: 10px; } .acts h2 { margin: 0 0 4px; }
    .act { text-align: left; border: 1px solid var(--mx-line-strong); border-radius: 12px; background: var(--mx-surface); color: var(--mx-ink);
      padding: 12px 16px; font: inherit; cursor: pointer; display: grid; gap: 2px; }
    .act:hover { border-color: var(--mx-indigo); } .act span { color: var(--mx-muted); font-size: 13.5px; }
    .hol { margin-top: 20px; } .pad { padding: 0 20px 14px; }
    .add { display: flex; gap: 8px; } .add input { font: inherit; padding: 6px 10px; border-radius: 8px; border: 1px solid var(--mx-line-strong); background: var(--mx-surface); color: var(--mx-ink); }
  `],
})
export class AdminMarket implements OnInit {
  private api = inject(Api);
  private notify = inject(Notify);
  private stream = inject(MarketStream);
  protected readonly status = signal<MarketStatus | null>(null);
  protected readonly holidays = signal<Holiday[]>([]);

  ngOnInit() {
    this.api.marketStatus().subscribe((s) => this.status.set(s));
    this.api.holidays().subscribe((h) => this.holidays.set(h));
  }
  protected run(a: 'force-open' | 'force-close' | 'clear-override' | 'eod') {
    this.api.marketControl(a).subscribe({
      next: (s) => { this.status.set(s); this.notify.ok(a === 'eod' ? 'End of day started; check Reports in a few seconds' : 'Market is now ' + s.status.toLowerCase()); },
      error: (e) => this.notify.error(e),
    });
  }
  protected add(date: string, name: string) {
    if (!date || !name) return;
    this.api.addHoliday(date, name).subscribe({ next: () => this.ngOnInit(), error: (e) => this.notify.error(e) });
  }
  protected remove(h: Holiday) { this.api.deleteHoliday(h.date).subscribe(() => this.ngOnInit()); }
}
