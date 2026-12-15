import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router } from '@angular/router';
import { Api } from '../core/api';
import { AppNotification } from '../core/models';
import { UserStream } from '../core/user-stream.service';

@Component({
  selector: 'mx-notifications',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <div class="page narrow">
      <div class="page-head">
        <div><h1>Notifications</h1><p>Order fills, IPO results, wallet changes and KYC updates.</p></div>
        <button class="chip" (click)="readAll()">Mark all read</button>
      </div>
      <section class="panel">
        @for (n of items(); track n.id) {
          <button class="item" [class.unread]="!n.read" (click)="open(n)">
            <span class="dot"></span>
            <span class="txt"><b>{{ n.title }}</b><span>{{ n.message }}</span></span>
            <small>{{ n.createdAt | date:'d MMM, h:mm a' }}</small>
          </button>
        } @empty {
          <p class="empty">Nothing yet. Place an order or apply for an IPO and updates will arrive here instantly.</p>
        }
        @if (more()) { <div class="pager"><button class="chip" (click)="next()">Show older</button></div> }
      </section>
    </div>
  `,
  styles: [`
    .narrow { max-width: 820px; }
    .item { width: 100%; display: grid; grid-template-columns: 10px 1fr auto; gap: 14px; align-items: start; text-align: left; border: 0;
      border-bottom: 1px solid var(--mx-line); background: transparent; font: inherit; color: var(--mx-ink); padding: 14px 20px; cursor: pointer; }
    .item:hover { background: var(--mx-raised); }
    .dot { width: 8px; height: 8px; border-radius: 50%; margin-top: 7px; }
    .unread .dot { background: var(--mx-indigo); }
    .txt { display: grid; gap: 2px; }
    .txt span { color: var(--mx-muted); font-size: 14px; }
    small { color: var(--mx-faint); white-space: nowrap; }
    .pager { display: flex; justify-content: center; padding: 12px; }
  `],
})
export class Notifications implements OnInit {
  private api = inject(Api);
  private stream = inject(UserStream);
  private router = inject(Router);
  protected readonly items = signal<AppNotification[]>([]);
  protected readonly more = signal(false);
  private page = 0;

  ngOnInit() { this.load(false); }

  private load(append: boolean) {
    this.api.notifications(this.page).subscribe((p) => {
      this.items.set(append ? [...this.items(), ...p.content] : p.content);
      this.more.set(p.page + 1 < p.totalPages);
    });
  }

  protected next() { this.page++; this.load(true); }

  protected readAll() {
    this.stream.markAllRead();
    this.items.update((l) => l.map((n) => ({ ...n, read: true })));
  }

  protected open(n: AppNotification) {
    if (!n.read) {
      this.api.markRead(n.id).subscribe(() => this.stream.unread.update((c) => Math.max(0, c - 1)));
      this.items.update((l) => l.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
    }
    if (n.link) this.router.navigateByUrl('/app' + n.link);
  }
}
