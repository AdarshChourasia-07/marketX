import { Injectable, effect, inject, signal } from '@angular/core';
import { RxStomp } from '@stomp/rx-stomp';
import { Subject } from 'rxjs';
import { Api } from './api';
import { AuthService } from './auth.service';
import { AppNotification } from './models';
import { Notify } from './notify.service';

/** Private updates for the logged-in user over /ws/user: notifications and order status. */
@Injectable({ providedIn: 'root' })
export class UserStream {
  private auth = inject(AuthService);
  private api = inject(Api);
  private notify = inject(Notify);
  private stomp: RxStomp | null = null;

  readonly unread = signal(0);
  readonly latest = signal<AppNotification[]>([]);
  readonly orderUpdates = new Subject<{ orderId: number; status: string; symbol: string }>();
  readonly walletChanged = new Subject<void>();

  constructor() {
    // connect when someone logs in, disconnect on logout
    effect(() => {
      const user = this.auth.user();
      if (user && !this.stomp) this.connect();
      if (!user && this.stomp) this.disconnect();
    });
  }

  private connect() {
    const stomp = new RxStomp();
    stomp.configure({
      brokerURL: `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws/user`,
      reconnectDelay: 4000,
      heartbeatIncoming: 0,
      heartbeatOutgoing: 15000,
      // always send the freshest access token when (re)connecting
      beforeConnect: async (client) => {
        client.configure({ connectHeaders: { Authorization: `Bearer ${this.auth.token() ?? ''}` } });
      },
    });
    stomp.watch('/user/queue/notifications').subscribe((m) => {
      const n = JSON.parse(m.body) as AppNotification;
      this.unread.update((c) => c + 1);
      this.latest.update((list) => [n, ...list].slice(0, 20));
      this.notify.ok(n.title + ': ' + n.message);
      if (n.type === 'KYC') this.auth.refresh().subscribe();   // new token carries KYC = VERIFIED
      if (n.type === 'WALLET' || n.type === 'IPO_ALLOTTED' || n.type === 'ORDER_EXECUTED') this.walletChanged.next();
    });
    stomp.watch('/user/queue/orders').subscribe((m) => this.orderUpdates.next(JSON.parse(m.body)));
    stomp.activate();
    this.stomp = stomp;
    this.loadRecent();
  }

  loadRecent() {
    this.api.unreadCount().subscribe({ next: (r) => this.unread.set(r.count), error: () => {} });
    this.api.notifications(0).subscribe({ next: (p) => this.latest.set(p.content), error: () => {} });
  }

  markAllRead() {
    this.api.markAllRead().subscribe(() => {
      this.unread.set(0);
      this.latest.update((l) => l.map((n) => ({ ...n, read: true })));
    });
  }

  private disconnect() {
    this.stomp?.deactivate();
    this.stomp = null;
    this.unread.set(0);
    this.latest.set([]);
  }
}
