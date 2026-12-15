import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Allocation, AppNotification, CandleSeries, Company, ContractNote, Holding, Holiday, Ipo, IpoBid, JobRun, KycStatus,
  LedgerEntry, MarketStatus, Movers, Order, OrderDetail, OrderPreview, OrderStats, Page, PortfolioSummary, Realized,
  ReportFile, StockDetail, StockQuote, User, UserStats, Wallet, Watchlist,
} from './models';

const API = '/api/v1';

function params(obj: Record<string, unknown>): HttpParams {
  let p = new HttpParams();
  for (const [k, v] of Object.entries(obj)) if (v !== null && v !== undefined && v !== '') p = p.set(k, String(v));
  return p;
}

/** A new key per user action: retries of the same action reuse it, so money never moves twice. */
export function newIdempotencyKey(): string {
  return crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}
const idem = (key: string) => ({ headers: new HttpHeaders({ 'Idempotency-Key': key }) });

/** One typed method per endpoint. Components never build URLs themselves. */
@Injectable({ providedIn: 'root' })
export class Api {
  private http = inject(HttpClient);

  // ---- user
  me() { return this.http.get<User>(`${API}/users/me`); }
  updateMe(body: { fullName: string; mobile: string }) { return this.http.patch<User>(`${API}/users/me`, body); }
  changePassword(body: { currentPassword: string; newPassword: string }) { return this.http.post<void>(`${API}/users/me/password`, body); }
  kyc() { return this.http.get<KycStatus>(`${API}/users/me/kyc`); }
  submitKyc(pan: string) { return this.http.post<KycStatus>(`${API}/users/me/kyc`, { pan }); }
  logoutAll() { return this.http.post<void>(`${API}/users/me/logout-all`, {}); }

  // ---- market
  marketStatus() { return this.http.get<MarketStatus>(`${API}/market/status`); }
  stocks(q: { q?: string; sector?: string; sort?: string; dir?: string; page?: number; size?: number } = {}) {
    return this.http.get<Page<StockQuote>>(`${API}/market/stocks`, { params: params({ size: 100, ...q }) });
  }
  stock(symbol: string) { return this.http.get<StockDetail>(`${API}/market/stocks/${symbol}`); }
  candles(symbol: string, range: string) { return this.http.get<CandleSeries>(`${API}/market/stocks/${symbol}/candles`, { params: params({ range }) }); }
  movers(limit = 5) { return this.http.get<Movers>(`${API}/market/movers`, { params: params({ limit }) }); }
  sectors() { return this.http.get<string[]>(`${API}/market/sectors`); }

  // ---- wallet
  wallet() { return this.http.get<Wallet>(`${API}/wallet`); }
  addMoney(amount: number, key: string) { return this.http.post<LedgerEntry>(`${API}/wallet/add`, { amount }, idem(key)); }
  withdraw(amount: number, key: string) { return this.http.post<LedgerEntry>(`${API}/wallet/withdraw`, { amount }, idem(key)); }
  ledger(q: { type?: string; from?: string; to?: string; page?: number; size?: number }) {
    return this.http.get<Page<LedgerEntry>>(`${API}/wallet/ledger`, { params: params(q) });
  }

  // ---- orders
  preview(body: { symbol: string; side: string; quantity: number }) { return this.http.post<OrderPreview>(`${API}/orders/preview`, body); }
  placeOrder(body: { symbol: string; side: string; quantity: number }, key: string) {
    return this.http.post<Order>(`${API}/orders`, { ...body, orderType: 'MARKET' }, idem(key));
  }
  orders(q: { status?: string; symbol?: string; side?: string; from?: string; to?: string; page?: number; size?: number }) {
    return this.http.get<Page<Order>>(`${API}/orders`, { params: params(q) });
  }
  order(id: number) { return this.http.get<OrderDetail>(`${API}/orders/${id}`); }
  cancelOrder(id: number) { return this.http.post<Order>(`${API}/orders/${id}/cancel`, {}); }

  // ---- portfolio
  summary() { return this.http.get<PortfolioSummary>(`${API}/portfolio/summary`); }
  holdings() { return this.http.get<{ asOf: string; holdings: Holding[] }>(`${API}/portfolio/holdings`); }
  realized(page = 0) { return this.http.get<Page<Realized>>(`${API}/portfolio/realized`, { params: params({ page, size: 50 }) }); }
  allocation() { return this.http.get<Allocation[]>(`${API}/portfolio/allocation`); }
  watchlists() { return this.http.get<Watchlist[]>(`${API}/watchlists`); }
  createWatchlist(name: string) { return this.http.post<Watchlist[]>(`${API}/watchlists`, { name }); }
  deleteWatchlist(id: number) { return this.http.delete<Watchlist[]>(`${API}/watchlists/${id}`); }
  addToWatchlist(id: number, symbol: string) { return this.http.post<Watchlist[]>(`${API}/watchlists/${id}/items`, { symbol }); }
  removeFromWatchlist(id: number, symbol: string) { return this.http.delete<Watchlist[]>(`${API}/watchlists/${id}/items/${symbol}`); }

  // ---- IPO
  ipos(status?: string) { return this.http.get<Ipo[]>(`${API}/ipos`, { params: params({ status }) }); }
  ipo(id: number) { return this.http.get<Ipo>(`${API}/ipos/${id}`); }
  myBids() { return this.http.get<IpoBid[]>(`${API}/ipos/my-bids`); }
  bid(id: number, body: { lots: number; bidPrice: number; cutOff: boolean }) { return this.http.post<IpoBid>(`${API}/ipos/${id}/bids`, body); }
  modifyBid(id: number, body: { lots: number; bidPrice: number; cutOff: boolean }) { return this.http.put<IpoBid>(`${API}/ipos/${id}/bids/me`, body); }
  withdrawBid(id: number) { return this.http.delete<void>(`${API}/ipos/${id}/bids/me`); }

  // ---- notifications and reports
  notifications(page = 0, unreadOnly = false) {
    return this.http.get<Page<AppNotification>>(`${API}/notifications`, { params: params({ page, size: 30, unreadOnly }) });
  }
  unreadCount() { return this.http.get<{ count: number }>(`${API}/notifications/unread-count`); }
  markRead(id: number) { return this.http.post<void>(`${API}/notifications/${id}/read`, {}); }
  markAllRead() { return this.http.post<void>(`${API}/notifications/read-all`, {}); }
  contractNotes() { return this.http.get<ContractNote[]>(`${API}/reports/contract-notes`); }

  // ---- admin
  adminUsers(q: { q?: string; status?: string; page?: number }) { return this.http.get<Page<User>>(`${API}/admin/users`, { params: params({ size: 25, ...q }) }); }
  adminUserStats() { return this.http.get<UserStats>(`${API}/admin/users/stats`); }
  lockUser(id: number, lock: boolean) { return this.http.post<void>(`${API}/admin/users/${id}/${lock ? 'lock' : 'unlock'}`, {}); }
  companies(status?: string) { return this.http.get<Company[]>(`${API}/admin/companies`, { params: params({ status }) }); }
  createCompany(body: Partial<Company>) { return this.http.post<Company>(`${API}/admin/companies`, body); }
  updateCompany(symbol: string, body: Partial<Company>) { return this.http.patch<Company>(`${API}/admin/companies/${symbol}`, body); }
  listCompany(symbol: string, price: number) { return this.http.post<Company>(`${API}/admin/companies/${symbol}/list`, { price }); }
  companySettings(symbol: string, volatility: string, circuitPct: number) {
    return this.http.put<Company>(`${API}/admin/companies/${symbol}/settings`, { volatility, circuitPct });
  }
  halt(symbol: string, reason: string) { return this.http.post<Company>(`${API}/admin/companies/${symbol}/halt`, { reason }); }
  resume(symbol: string) { return this.http.post<Company>(`${API}/admin/companies/${symbol}/resume`, {}); }
  holidays() { return this.http.get<Holiday[]>(`${API}/admin/holidays`); }
  addHoliday(date: string, name: string) { return this.http.post<Holiday>(`${API}/admin/holidays`, { date, name }); }
  deleteHoliday(date: string) { return this.http.delete<void>(`${API}/admin/holidays/${date}`); }
  marketControl(action: 'force-open' | 'force-close' | 'clear-override' | 'eod') { return this.http.post<MarketStatus>(`${API}/admin/market/${action}`, {}); }
  orderStats() { return this.http.get<OrderStats>(`${API}/admin/orders/stats`); }
  adminOrders(q: { userId?: number; status?: string; symbol?: string; page?: number }) {
    return this.http.get<Page<Order>>(`${API}/admin/orders`, { params: params({ size: 25, ...q }) });
  }
  adminIpos() { return this.http.get<Ipo[]>(`${API}/admin/ipos`); }
  createIpo(body: unknown) { return this.http.post<Ipo>(`${API}/admin/ipos`, body); }
  ipoAction(id: number, action: 'publish' | 'close-now' | 'allot-now' | 'cancel') { return this.http.post<unknown>(`${API}/admin/ipos/${id}/${action}`, {}); }
  listIpo(id: number, listingPrice: number | null) { return this.http.post<Ipo>(`${API}/admin/ipos/${id}/listing`, listingPrice ? { listingPrice } : {}); }
  ipoBids(id: number) { return this.http.get<IpoBid[]>(`${API}/admin/ipos/${id}/bids`); }
  jobs(page = 0) { return this.http.get<Page<JobRun>>(`${API}/admin/reports/jobs`, { params: params({ page, size: 30 }) }); }
  reportFiles(folder: 'bhavcopy' | 'ipo' | 'failed') { return this.http.get<ReportFile[]>(`${API}/admin/reports/files/${folder}`); }
  rerunEod(date: string) { return this.http.post<unknown>(`${API}/admin/reports/eod/run`, {}, { params: params({ date }) }); }

  /** Downloads go through HttpClient so the access token is attached, then save as a file. */
  download(path: string, fileName: string): Observable<void> {
    return new Observable<void>((sub) => {
      const s = this.http.get(`${API}${path}`, { responseType: 'blob' }).subscribe({
        next: (blob) => {
          const url = URL.createObjectURL(blob);
          const a = document.createElement('a');
          a.href = url;
          a.download = fileName;
          a.click();
          setTimeout(() => URL.revokeObjectURL(url), 1000);
          sub.next();
          sub.complete();
        },
        error: (e) => sub.error(e),
      });
      return () => s.unsubscribe();
    });
  }
}
