import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { JobRun, MarketStatus, OrderStats, UserStats } from '../../core/models';
import { Status, label } from '../../shared/bits';
import { FORMAT } from '../../shared/format';

@Component({
  selector: 'mx-admin-overview',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink, Status, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>Exchange overview</h1><p>Trading day {{ stats()?.tradeDate | date:'d MMM y' }}</p></div>
        <button class="chip" (click)="load()">Refresh</button></div>

      <section class="tiles">
        <a class="panel tile" routerLink="/admin/market"><span>Market</span><b><mx-status [value]="market()?.status ?? '…'" /></b><small>{{ market()?.mode }}{{ market()?.override && market()?.override !== 'NONE' ? ', override ' + market()?.override : '' }}</small></a>
        <div class="panel tile"><span>Traded value today</span><b class="num">{{ stats()?.tradedValue | cinr }}</b><small>{{ stats()?.total | qty }} orders</small></div>
        <div class="panel tile"><span>Active traders</span><b class="num">{{ stats()?.activeTraders | qty }}</b><small>placed an order today</small></div>
        <a class="panel tile" routerLink="/admin/users"><span>Investors</span><b class="num">{{ users()?.investors | qty }}</b><small>{{ users()?.kycVerified | qty }} KYC verified</small></a>
      </section>

      <div class="grid-2">
        <section class="panel">
          <div class="panel-head"><h2>Orders by status</h2></div>
          <ul class="bars">
            @for (s of byStatus(); track s.key) {
              <li><span>{{ s.label }}</span><i><em [style.width.%]="s.pct" [class]="s.key"></em></i><b class="num">{{ s.count }}</b></li>
            } @empty { <li class="muted">No orders yet today.</li> }
          </ul>
        </section>
        <section class="panel">
          <div class="panel-head"><h2>Most traded</h2></div>
          <table class="grid"><thead><tr><th>Stock</th><th class="r">Qty</th><th class="r">Value</th></tr></thead><tbody>
            @for (t of stats()?.topTraded ?? []; track t.symbol) {
              <tr><td><b>{{ t.symbol }}</b></td><td class="r">{{ t.quantity | qty }}</td><td class="r">{{ t.value | cinr }}</td></tr>
            } @empty { <tr><td colspan="3" class="muted">Nothing traded yet.</td></tr> }
          </tbody></table>
        </section>
      </div>

      <section class="panel jobs">
        <div class="panel-head"><h2>Recent batch jobs</h2><a class="chip" routerLink="/admin/reports">All reports</a></div>
        <table class="grid"><thead><tr><th>Job</th><th>Run</th><th>Status</th><th class="r">In / out</th><th>Started</th></tr></thead><tbody>
          @for (j of jobs(); track j.id) {
            <tr><td><b>{{ j.jobName }}</b></td><td class="muted">{{ j.runKey }}</td><td><mx-status [value]="j.status" /></td>
              <td class="r">{{ j.recordsIn }} / {{ j.recordsOut }}</td><td class="muted">{{ j.startedAt | date:'d MMM, HH:mm' }}</td></tr>
          } @empty { <tr><td colspan="5" class="muted">No job has run yet. The end-of-day job runs when the market closes.</td></tr> }
        </tbody></table>
      </section>
    </div>`,
  styles: [`
    .tiles { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 20px; }
    .tile { padding: 18px 20px; display: grid; gap: 4px; text-decoration: none; color: inherit; }
    .tile span { font-size: 13px; color: var(--mx-muted); font-weight: 600; }
    .tile b { font-size: 26px; font-weight: 800; letter-spacing: -0.02em; }
    .tile small { color: var(--mx-faint); }
    .bars { list-style: none; margin: 0; padding: 8px 20px 18px; display: grid; gap: 10px; }
    .bars li { display: grid; grid-template-columns: 110px 1fr 50px; gap: 12px; align-items: center; font-size: 14px; }
    .bars i { display: block; height: 10px; background: var(--mx-raised); border-radius: 5px; overflow: hidden; }
    .bars em { display: block; height: 100%; background: var(--mx-indigo); }
    .bars em.EXECUTED { background: var(--mx-gain); } .bars em.REJECTED, .bars em.FAILED { background: var(--mx-loss); }
    .bars em.CANCELLED { background: var(--mx-faint); }
    .bars b { text-align: right; }
    .jobs { margin-top: 20px; }
    @media (max-width: 960px) { .tiles { grid-template-columns: 1fr 1fr; } }
  `],
})
export class AdminOverview implements OnInit {
  private api = inject(Api);
  protected readonly stats = signal<OrderStats | null>(null);
  protected readonly users = signal<UserStats | null>(null);
  protected readonly market = signal<MarketStatus | null>(null);
  protected readonly jobs = signal<JobRun[]>([]);
  protected readonly byStatus = signal<{ key: string; label: string; count: number; pct: number }[]>([]);

  ngOnInit() { this.load(); }

  protected load() {
    this.api.orderStats().subscribe((s) => {
      this.stats.set(s);
      const max = Math.max(1, ...Object.values(s.byStatus));
      this.byStatus.set(Object.entries(s.byStatus).sort((a, b) => b[1] - a[1])
        .map(([key, count]) => ({ key, label: label(key), count, pct: (count / max) * 100 })));
    });
    this.api.adminUserStats().subscribe((u) => this.users.set(u));
    this.api.marketStatus().subscribe((m) => this.market.set(m));
    this.api.jobs().subscribe((p) => this.jobs.set(p.content.slice(0, 8)));
  }
}
