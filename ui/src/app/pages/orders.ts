import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Api } from '../core/api';
import { ContractNote, Order, OrderDetail } from '../core/models';
import { Notify } from '../core/notify.service';
import { UserStream } from '../core/user-stream.service';
import { Status, label } from '../shared/bits';
import { FORMAT } from '../shared/format';
import { Icon } from '../shared/icon';

@Component({
  selector: 'mx-orders',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe, RouterLink, Status, Icon, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Orders</h1><p>Every order with its result. Rejected and failed orders never move money.</p></div>
        <div class="seg">
          <button [class.on]="tab() === 'orders'" (click)="tab.set('orders')">Orders</button>
          <button [class.on]="tab() === 'notes'" (click)="tab.set('notes'); loadNotes()">Contract notes</button>
        </div>
      </div>

      @if (tab() === 'orders') {
        <div class="chips filters">
          @for (f of filters; track f.value) {
            <button class="chip" [class.on]="status() === f.value" (click)="setStatus(f.value)">{{ f.label }}</button>
          }
        </div>
        <div class="grid-2 wide">
          <section class="panel">
            <div class="table-wrap">
              <table class="grid">
                <thead><tr><th>Time</th><th>Stock</th><th>Side</th><th class="r">Qty</th><th class="r">Price</th><th class="r">Net amount</th><th>Status</th></tr></thead>
                <tbody>
                  @for (o of orders(); track o.id) {
                    <tr class="link" [class.sel]="selected()?.order?.id === o.id" (click)="select(o)" tabindex="0" (keydown.enter)="select(o)">
                      <td class="muted">{{ o.placedAt | date:'d MMM, HH:mm:ss' }}</td>
                      <td><b>{{ o.symbol }}</b></td>
                      <td><span [class]="o.side === 'BUY' ? 'gain' : 'loss'">{{ o.side === 'BUY' ? 'Buy' : 'Sell' }}</span></td>
                      <td class="r">{{ o.quantity | qty }}</td>
                      <td class="r">{{ (o.fillPrice ?? o.quotePrice) | number:'1.2-2' }}</td>
                      <td class="r">{{ o.netAmount | inr }}</td>
                      <td><mx-status [value]="o.status" /></td>
                    </tr>
                  } @empty {
                    <tr><td colspan="7"><div class="empty"><h3>No orders here</h3><p>Pick a stock in <a routerLink="/app/explore">Explore</a> and buy your first share.</p></div></td></tr>
                  }
                </tbody>
              </table>
            </div>
            @if (totalPages() > 1) {
              <div class="pager">
                <button class="chip" [disabled]="page() === 0" (click)="go(page() - 1)">Previous</button>
                <span class="muted small">Page {{ page() + 1 }} of {{ totalPages() }}</span>
                <button class="chip" [disabled]="page() + 1 >= totalPages()" (click)="go(page() + 1)">Next</button>
              </div>
            }
          </section>

          <section class="panel panel-pad detail">
            @if (selected(); as d) {
              <div class="d-head">
                <h2>{{ d.order.side === 'BUY' ? 'Buy' : 'Sell' }} {{ d.order.quantity }} {{ d.order.symbol }}</h2>
                <mx-status [value]="d.order.status" />
              </div>
              <p class="muted small">Order #{{ d.order.id }}, placed {{ d.order.placedAt | date:'d MMM y, HH:mm:ss' }}</p>
              @if (d.order.reasonMessage) { <p class="reason">{{ d.order.reasonMessage }}</p> }
              @if (d.order.charges; as c) {
                <dl class="lines">
                  <div><dt>Fill price</dt><dd>{{ d.order.fillPrice | inr }}</dd></div>
                  <div><dt>Trade value</dt><dd>{{ d.order.grossAmount | inr }}</dd></div>
                  <div class="sub"><dt>Brokerage</dt><dd>{{ c.brokerage | inr }}</dd></div>
                  <div class="sub"><dt>STT</dt><dd>{{ c.stt | inr }}</dd></div>
                  <div class="sub"><dt>Exchange fee</dt><dd>{{ c.exchange | inr }}</dd></div>
                  <div class="sub"><dt>GST</dt><dd>{{ c.gst | inr }}</dd></div>
                  <div class="sub"><dt>Stamp duty</dt><dd>{{ c.stamp | inr }}</dd></div>
                  <div class="tot"><dt>Net {{ d.order.side === 'BUY' ? 'paid' : 'received' }}</dt><dd>{{ d.order.netAmount | inr }}</dd></div>
                </dl>
              }
              <h3 class="tl-title">What happened</h3>
              <ol class="timeline">
                @for (e of d.events; track $index) {
                  <li><b>{{ statusLabel(e.toStatus) }}</b><span>{{ e.detail }}</span><small>{{ e.at | date:'HH:mm:ss.SSS' }}</small></li>
                }
              </ol>
              @if (d.order.status === 'PLACED' || d.order.status === 'RESERVED') {
                <button class="chip" (click)="cancel(d.order)">Cancel order</button>
              }
            } @else {
              <p class="empty">Select an order to see its charges and every step it went through.</p>
            }
          </section>
        </div>
      } @else {
        <section class="panel">
          <div class="table-wrap">
            <table class="grid">
              <thead><tr><th>Trade date</th><th class="r">Trades</th><th class="r">Bought</th><th class="r">Sold</th><th class="r">Charges</th><th></th></tr></thead>
              <tbody>
                @for (n of notes(); track n.id) {
                  <tr>
                    <td><b>{{ n.tradeDate | date:'d MMM y' }}</b></td>
                    <td class="r">{{ n.tradeCount }}</td>
                    <td class="r">{{ n.buyValue | inr }}</td>
                    <td class="r">{{ n.sellValue | inr }}</td>
                    <td class="r">{{ n.totalCharges | inr }}</td>
                    <td class="r"><button class="chip" (click)="download(n)"><mx-icon name="download" [size]="16" /> CSV</button></td>
                  </tr>
                } @empty {
                  <tr><td colspan="6"><div class="empty"><h3>No contract notes yet</h3>
                    <p>A note is generated by the end-of-day job for each day you trade (at midnight IST in 24x7 mode).</p></div></td></tr>
                }
              </tbody>
            </table>
          </div>
        </section>
      }
    </div>
  `,
  styles: [`
    .filters { margin-bottom: 16px; }
    .wide { grid-template-columns: minmax(0, 1.7fr) minmax(0, 1fr); }
    tr.sel td { background: var(--mx-indigo-soft); }
    .pager { display: flex; justify-content: center; align-items: center; gap: 12px; padding: 12px; border-top: 1px solid var(--mx-line); }
    .detail { position: sticky; top: calc(var(--mx-top) + 50px); }
    .d-head { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
    .reason { margin-top: 12px; padding: 10px 12px; border-radius: 10px; background: var(--mx-raised); }
    .lines { margin: 16px 0; display: grid; gap: 6px; font-variant-numeric: tabular-nums; }
    .lines div { display: flex; justify-content: space-between; }
    .lines dt { color: var(--mx-muted); }
    .lines dd { margin: 0; font-weight: 650; }
    .lines .sub { font-size: 13px; padding-left: 12px; }
    .lines .tot { border-top: 1px solid var(--mx-line); padding-top: 8px; }
    .lines .tot dd { font-weight: 800; }
    .tl-title { margin: 18px 0 10px; }
    .timeline { list-style: none; margin: 0 0 16px; padding: 0 0 0 18px; border-left: 2px solid var(--mx-line); display: grid; gap: 12px; }
    .timeline li { position: relative; display: grid; font-size: 14px; }
    .timeline li::before { content: ''; position: absolute; left: -25px; top: 5px; width: 10px; height: 10px; border-radius: 50%;
      background: var(--mx-indigo); border: 2px solid var(--mx-surface); }
    .timeline span { color: var(--mx-muted); }
    .timeline small { color: var(--mx-faint); }
    @media (max-width: 960px) { .wide { grid-template-columns: 1fr; } .detail { position: static; } }
  `],
})
export class Orders implements OnInit {
  private api = inject(Api);
  private notify = inject(Notify);
  private stream = inject(UserStream);
  private destroyRef = inject(DestroyRef);

  protected readonly filters = [
    { label: 'All', value: '' }, { label: 'Executed', value: 'EXECUTED' }, { label: 'Rejected', value: 'REJECTED' },
    { label: 'Failed', value: 'FAILED' }, { label: 'Cancelled', value: 'CANCELLED' },
  ];
  protected readonly tab = signal<'orders' | 'notes'>('orders');
  protected readonly status = signal('');
  protected readonly page = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly orders = signal<Order[]>([]);
  protected readonly selected = signal<OrderDetail | null>(null);
  protected readonly notes = signal<ContractNote[]>([]);

  ngOnInit() {
    this.load();
    this.stream.orderUpdates.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.load());
  }

  protected statusLabel(s: string) { return label(s); }

  protected setStatus(v: string) { this.status.set(v); this.page.set(0); this.load(); }
  protected go(p: number) { this.page.set(p); this.load(); }

  private load() {
    this.api.orders({ status: this.status(), page: this.page(), size: 20 }).subscribe((p) => {
      this.orders.set(p.content);
      this.totalPages.set(p.totalPages);
      if (!this.selected() && p.content.length) this.select(p.content[0]);
    });
  }

  protected select(o: Order) { this.api.order(o.id).subscribe((d) => this.selected.set(d)); }

  protected cancel(o: Order) {
    this.api.cancelOrder(o.id).subscribe({
      next: () => { this.notify.ok('Order cancelled'); this.load(); this.select(o); },
      error: (e) => this.notify.error(e),
    });
  }

  loadNotes() { this.api.contractNotes().subscribe((n) => this.notes.set(n)); }

  protected download(n: ContractNote) {
    this.api.download(`/reports/contract-notes/${n.id}/download`, `contract-note-${n.tradeDate}.csv`)
      .subscribe({ error: (e) => this.notify.error(e) });
  }
}
