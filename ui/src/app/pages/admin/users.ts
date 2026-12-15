import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Api } from '../../core/api';
import { Order, User } from '../../core/models';
import { Notify } from '../../core/notify.service';
import { Status } from '../../shared/bits';
import { FORMAT } from '../../shared/format';

@Component({
  selector: 'mx-admin-users',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, Status, ...FORMAT],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>Users</h1><p>Search investors, lock accounts and look at their orders.</p></div>
        <input class="search" placeholder="Name, email or mobile" (keyup.enter)="search($any($event.target).value)" /></div>
      <div class="layout">
        <section class="panel"><div class="table-wrap"><table class="grid">
          <thead><tr><th>User</th><th>Role</th><th>KYC</th><th>Status</th><th>Joined</th><th class="r"></th></tr></thead>
          <tbody>
            @for (u of users(); track u.id) {
              <tr class="link" [class.sel]="sel()?.id === u.id" (click)="select(u)">
                <td><b>{{ u.fullName }}</b><br /><small class="muted">{{ u.email }}</small></td>
                <td>{{ u.roles.join(', ') }}</td><td><mx-status [value]="u.kycStatus" /></td><td><mx-status [value]="u.status" /></td>
                <td class="muted">{{ u.createdAt | date:'d MMM y' }}</td>
                <td class="r" (click)="$event.stopPropagation()">
                  @if (!u.roles.includes('ADMIN')) {
                    <button class="chip" (click)="lock(u, u.status !== 'LOCKED')">{{ u.status === 'LOCKED' ? 'Unlock' : 'Lock' }}</button>
                  }
                </td>
              </tr>
            } @empty { <tr><td colspan="6" class="empty">No users found.</td></tr> }
          </tbody></table></div>
          @if (more()) { <div class="pager"><button class="chip" (click)="next()">Show more</button></div> }
        </section>
        <aside class="panel">
          @if (sel(); as u) {
            <div class="panel-head"><h2>Orders by {{ u.fullName }}</h2></div>
            <table class="grid"><tbody>
              @for (o of orders(); track o.id) {
                <tr><td class="muted">{{ o.placedAt | date:'d MMM, HH:mm' }}</td><td><b [class]="o.side === 'BUY' ? 'gain' : 'loss'">{{ o.side }}</b> {{ o.quantity }} {{ o.symbol }}</td>
                  <td><mx-status [value]="o.status" /></td><td class="r">{{ o.netAmount | inr }}</td></tr>
              } @empty { <tr><td class="muted">No orders.</td></tr> }
            </tbody></table>
          } @else { <p class="empty">Select a user to see their orders.</p> }
        </aside>
      </div>
    </div>`,
  styles: [`
    .search { font: inherit; padding: 9px 14px; border-radius: 10px; border: 1.5px solid var(--mx-line-strong); background: var(--mx-surface); color: var(--mx-ink); min-width: 260px; }
    .layout { display: grid; grid-template-columns: 1.3fr 1fr; gap: 20px; align-items: start; }
    tr.sel { background: var(--mx-indigo-soft); }
    .pager { display: flex; justify-content: center; padding: 12px; }
    @media (max-width: 1100px) { .layout { grid-template-columns: 1fr; } }
  `],
})
export class AdminUsers implements OnInit {
  private api = inject(Api);
  private notify = inject(Notify);
  protected readonly users = signal<User[]>([]);
  protected readonly sel = signal<User | null>(null);
  protected readonly orders = signal<Order[]>([]);
  protected readonly more = signal(false);
  private q = '';
  private page = 0;

  ngOnInit() { this.load(false); }
  private load(append: boolean) {
    this.api.adminUsers({ q: this.q, page: this.page }).subscribe((p) => {
      this.users.set(append ? [...this.users(), ...p.content] : p.content);
      this.more.set(p.page + 1 < p.totalPages);
    });
  }
  protected search(q: string) { this.q = q; this.page = 0; this.load(false); }
  protected next() { this.page++; this.load(true); }
  protected select(u: User) { this.sel.set(u); this.api.adminOrders({ userId: u.id }).subscribe((p) => this.orders.set(p.content)); }
  protected lock(u: User, lock: boolean) {
    this.api.lockUser(u.id, lock).subscribe({
      next: () => { this.notify.ok(lock ? `${u.fullName} locked and logged out` : `${u.fullName} unlocked`); this.load(false); },
      error: (e) => this.notify.error(e) });
  }
}
