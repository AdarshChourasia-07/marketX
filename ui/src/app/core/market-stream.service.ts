import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { RxStomp } from '@stomp/rx-stomp';
import { Observable, map } from 'rxjs';
import { MarketStatus, StockDetail, Tick } from './models';

function wsUrl(path: string) {
  return `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}${path}`;
}

/**
 * Live market data over STOMP (/ws/market, public). Holds the latest tick per symbol in a signal so
 * any component can read live prices; a single connection is shared by the whole app.
 */
@Injectable({ providedIn: 'root' })
export class MarketStream {
  private http = inject(HttpClient);
  private stomp = new RxStomp();

  readonly ticks = signal<Record<string, Tick>>({});
  readonly status = signal<MarketStatus | null>(null);
  readonly connected = signal(false);
  private started = false;

  start() {
    if (this.started) return;
    this.started = true;
    this.stomp.configure({ brokerURL: wsUrl('/ws/market'), reconnectDelay: 3000, heartbeatIncoming: 0, heartbeatOutgoing: 15000 });
    this.stomp.connected$.subscribe(() => this.connected.set(true));
    this.stomp.stompErrors$.subscribe(() => this.connected.set(false));
    this.stomp.webSocketErrors$.subscribe(() => this.connected.set(false));
    this.stomp.watch('/topic/prices').subscribe((m) => {
      const batch = JSON.parse(m.body) as { ticks: Tick[] };
      const next = { ...this.ticks() };
      for (const t of batch.ticks) next[t.s] = t;
      this.ticks.set(next);
    });
    this.stomp.watch('/topic/market-status').subscribe((m) => this.status.set(JSON.parse(m.body)));
    this.stomp.activate();
    this.refreshStatus();
  }

  refreshStatus() {
    this.http.get<MarketStatus>('/api/v1/market/status').subscribe({ next: (s) => this.status.set(s), error: () => {} });
  }

  /** Full detail for one symbol, every tick (stock page). */
  symbol(symbol: string): Observable<StockDetail> {
    return this.stomp.watch(`/topic/prices/${symbol}`).pipe(map((m) => JSON.parse(m.body) as StockDetail));
  }

  tick(symbol: string): Tick | undefined {
    return this.ticks()[symbol];
  }
}
