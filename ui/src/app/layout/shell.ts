import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatMenuModule } from '@angular/material/menu';
import { Api } from '../core/api';
import { AuthService } from '../core/auth.service';
import { StockQuote } from '../core/models';
import { ThemeService } from '../core/theme.service';
import { UserStream } from '../core/user-stream.service';
import { Avatar } from '../shared/bits';
import { Icon } from '../shared/icon';
import { MarketPill } from './market-pill';
import { TickerTape } from './ticker-tape';

interface NavItem { path: string; label: string; icon: string; exact?: boolean; }

@Component({
  selector: 'mx-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatMenuModule, DatePipe, Icon, Avatar, MarketPill, TickerTape],
  template: `
    <aside class="rail">
      <a class="brand" [routerLink]="home()" aria-label="MarketX home">
        <span class="mark">X</span><span class="word">MarketX</span>
      </a>
      <nav>
        @for (n of nav(); track n.path) {
          <a [routerLink]="n.path" routerLinkActive="on" [routerLinkActiveOptions]="{ exact: !!n.exact }">
            <mx-icon [name]="n.icon" />{{ n.label }}
          </a>
        }
      </nav>
      <div class="rail-foot">
        @if (auth.isAdmin()) {
          <a routerLink="/app/explore" class="sub">View market as investor</a>
        }
      </div>
    </aside>

    <div class="main">
      <header class="top">
        <div class="search">
          <mx-icon name="search" [size]="18" />
          <input type="search" placeholder="Search stocks, e.g. MXTECH or Bharat" [value]="query()"
                 (input)="onSearch($any($event.target).value)" (keydown.enter)="go(results()[0])"
                 (keydown.escape)="query.set('')" (blur)="closeSoon()" aria-label="Search stocks" />
          @if (query() && results().length) {
            <ul class="results" role="listbox">
              @for (s of results(); track s.symbol) {
                <li role="option" (mousedown)="go(s)">
                  <mx-avatar [symbol]="s.symbol" [color]="s.logoColor" [size]="28" />
                  <span><b>{{ s.symbol }}</b><small>{{ s.name }}</small></span>
                </li>
              }
            </ul>
          }
        </div>
        <span class="spacer"></span>
        <mx-market-pill class="hide-sm" />
        <button class="icon-btn" (click)="theme.toggle()" [attr.aria-label]="theme.dark() ? 'Use light theme' : 'Use dark theme'">
          <mx-icon [name]="theme.dark() ? 'sun' : 'moon'" />
        </button>
        <button class="icon-btn" [matMenuTriggerFor]="bell" aria-label="Notifications">
          <mx-icon name="bell" />
          @if (stream.unread()) { <span class="count">{{ stream.unread() > 9 ? '9+' : stream.unread() }}</span> }
        </button>
        <mat-menu #bell="matMenu" xPosition="before" class="mx-bell">
          <div class="bell-head" (click)="$event.stopPropagation()">
            <b>Notifications</b>
            @if (stream.unread()) { <button class="link" (click)="stream.markAllRead()">Mark all read</button> }
          </div>
          @for (n of stream.latest().slice(0, 6); track n.id) {
            <button mat-menu-item class="bell-item" [class.unread]="!n.read" (click)="open(n.link)">
              <b>{{ n.title }}</b><span>{{ n.message }}</span><small>{{ n.createdAt | date:'d MMM, h:mm a' }}</small>
            </button>
          } @empty {
            <p class="bell-empty">No notifications yet. Order fills, IPO results and wallet changes show up here.</p>
          }
          <button mat-menu-item routerLink="/app/notifications" class="bell-all">See all notifications</button>
        </mat-menu>
        <button class="me" [matMenuTriggerFor]="me" aria-label="Account menu">
          <span class="initials">{{ initials() }}</span>
        </button>
        <mat-menu #me="matMenu" xPosition="before">
          <div class="me-head">
            <b>{{ auth.user()?.fullName }}</b>
            <span>{{ auth.user()?.email }}</span>
          </div>
          @if (auth.isInvestor()) {
            <button mat-menu-item routerLink="/app/profile"><mx-icon name="user" [size]="18" /> Profile and KYC</button>
          }
          <button mat-menu-item (click)="auth.logout()"><mx-icon name="logout" [size]="18" /> Log out</button>
        </mat-menu>
      </header>
      <mx-ticker-tape />
      <main><router-outlet /></main>
    </div>

    <nav class="bottom" aria-label="Main">
      @for (n of nav().slice(0, 5); track n.path) {
        <a [routerLink]="n.path" routerLinkActive="on" [routerLinkActiveOptions]="{ exact: !!n.exact }">
          <mx-icon [name]="n.icon" [size]="22" /><span>{{ n.label }}</span>
        </a>
      }
    </nav>
  `,
  styles: [`
    .me-head { display: grid; gap: 2px; padding: 12px 16px 10px; margin-bottom: 4px; border-bottom: 1px solid var(--mx-line); min-width: 220px; }
    .me-head b { font-size: 15px; }
    .me-head span { font-size: 13px; color: var(--mx-muted); }
    :host { display: block; min-height: 100vh; }
    .rail { position: fixed; inset: 0 auto 0 0; width: var(--mx-rail); background: var(--mx-surface);
      border-right: 1px solid var(--mx-line); display: flex; flex-direction: column; padding: 18px 14px; z-index: 20; }
    .brand { display: flex; align-items: center; gap: 10px; padding: 4px 8px 22px; color: var(--mx-ink); text-decoration: none; }
    .mark { width: 32px; height: 32px; border-radius: 9px; background: var(--mx-indigo); color: #fff; display: grid; place-items: center;
      font-weight: 800; font-size: 18px; box-shadow: inset 0 -3px 0 var(--mx-marigold); }
    html.dark .mark { color: #0d1221; }
    .word { font-weight: 800; font-size: 19px; letter-spacing: -0.02em; }
    nav { display: grid; gap: 2px; }
    nav a { display: flex; align-items: center; gap: 12px; padding: 10px 12px; border-radius: 10px; color: var(--mx-muted);
      font-weight: 650; font-size: 14.5px; text-decoration: none; }
    nav a:hover { background: var(--mx-raised); color: var(--mx-ink); }
    nav a.on { background: var(--mx-indigo-soft); color: var(--mx-indigo-ink); }
    .rail-foot { margin-top: auto; display: grid; gap: 10px; padding: 0 8px; }
    .rail-foot .sub { font-size: 13px; font-weight: 600; }
    .note { font-size: 12px; color: var(--mx-faint); line-height: 1.4; }

    .main { margin-left: var(--mx-rail); min-height: 100vh; }
    .top { position: sticky; top: 0; z-index: 15; height: var(--mx-top); display: flex; align-items: center; gap: 10px;
      padding: 0 20px; background: color-mix(in srgb, var(--mx-bg) 88%, transparent); backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--mx-line); }
    .spacer { flex: 1; }
    .search { position: relative; display: flex; align-items: center; gap: 8px; width: min(420px, 100%);
      background: var(--mx-surface); border: 1px solid var(--mx-line); border-radius: 10px; padding: 0 12px; color: var(--mx-faint); }
    .search:focus-within { border-color: var(--mx-indigo); }
    .search input { border: 0; outline: 0; background: transparent; font: inherit; font-size: 14px; color: var(--mx-ink); height: 38px; width: 100%; }
    .results { position: absolute; top: 44px; left: 0; right: 0; margin: 0; padding: 6px; list-style: none; background: var(--mx-surface);
      border: 1px solid var(--mx-line); border-radius: 12px; box-shadow: 0 12px 32px rgba(13, 18, 33, .14); z-index: 30; }
    .results li { display: flex; align-items: center; gap: 10px; padding: 8px; border-radius: 8px; cursor: pointer; color: var(--mx-ink); }
    .results li:hover { background: var(--mx-raised); }
    .results small { display: block; color: var(--mx-muted); font-size: 12.5px; }
    .icon-btn, .me { position: relative; border: 0; background: transparent; color: var(--mx-muted); width: 38px; height: 38px;
      border-radius: 10px; display: grid; place-items: center; cursor: pointer; }
    .icon-btn:hover { background: var(--mx-raised); color: var(--mx-ink); }
    .count { position: absolute; top: 3px; right: 2px; min-width: 18px; height: 18px; padding: 0 4px; border-radius: 9px;
      background: var(--mx-loss); color: #fff; font-size: 11px; font-weight: 700; display: grid; place-items: center; }
    .initials { width: 34px; height: 34px; border-radius: 50%; background: var(--mx-indigo); color: #fff; display: grid;
      place-items: center; font-weight: 750; font-size: 13px; }
    html.dark .initials { color: #0d1221; }
    main { min-height: calc(100vh - var(--mx-top) - 34px); }
    .bottom { display: none; }

    @media (max-width: 1023px) {
      .rail { display: none; }
      .main { margin-left: 0; }
      .hide-sm { display: none; }
      .top { padding: 0 12px; }
      .bottom { display: flex; position: fixed; inset: auto 0 0 0; height: 64px; background: var(--mx-surface);
        border-top: 1px solid var(--mx-line); z-index: 20; padding-bottom: env(safe-area-inset-bottom); }
      .bottom a { flex: 1; display: grid; place-items: center; align-content: center; gap: 2px; color: var(--mx-faint);
        font-size: 11px; font-weight: 650; text-decoration: none; }
      .bottom a.on { color: var(--mx-indigo-ink); }
    }
  `],
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  protected readonly stream = inject(UserStream);
  private api = inject(Api);
  private router = inject(Router);

  protected readonly query = signal('');
  private all = signal<StockQuote[]>([]);

  protected readonly nav = computed<NavItem[]>(() => this.auth.isAdmin()
    ? [
        { path: '/admin', label: 'Overview', icon: 'grid', exact: true },
        { path: '/admin/companies', label: 'Companies', icon: 'building' },
        { path: '/admin/ipos', label: 'IPOs', icon: 'ipo' },
        { path: '/admin/market', label: 'Market', icon: 'pulse' },
        { path: '/admin/users', label: 'Users', icon: 'users' },
        { path: '/admin/reports', label: 'Reports', icon: 'file' },
      ]
    : [
        { path: '/app', label: 'Home', icon: 'home', exact: true },
        { path: '/app/explore', label: 'Explore', icon: 'explore' },
        { path: '/app/portfolio', label: 'Portfolio', icon: 'portfolio' },
        { path: '/app/orders', label: 'Orders', icon: 'orders' },
        { path: '/app/ipo', label: 'IPO', icon: 'ipo' },
        { path: '/app/wallet', label: 'Wallet', icon: 'wallet' },
      ]);

  protected readonly home = computed(() => (this.auth.isAdmin() ? '/admin' : '/app'));
  protected readonly initials = computed(() =>
    (this.auth.user()?.fullName ?? '?').split(' ').map((p) => p[0]).slice(0, 2).join('').toUpperCase());

  protected readonly results = computed(() => {
    const q = this.query().trim().toUpperCase();
    if (!q) return [];
    return this.all().filter((s) => s.symbol.includes(q) || s.name.toUpperCase().includes(q)).slice(0, 7);
  });

  protected onSearch(v: string) {
    this.query.set(v);
    if (!this.all().length) this.api.stocks({ size: 100 }).subscribe((p) => this.all.set(p.content));
  }

  protected go(s: StockQuote | undefined) {
    if (!s) return;
    this.query.set('');
    this.router.navigate(['/app/stock', s.symbol]);
  }

  protected closeSoon() { setTimeout(() => this.query.set(''), 150); }

  protected open(link: string | null) { if (link) this.router.navigateByUrl('/app' + link); }
}
