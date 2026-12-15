import { Holding, Tick } from '../core/models';

/** Re-values holdings with the latest ticks so P&L moves with the market. */
export function liveHoldings(holdings: Holding[], ticks: Record<string, Tick>): Holding[] {
  return holdings.map((h) => {
    const t = ticks[h.symbol];
    const ltp = t ? t.p : Number(h.ltp);
    const invested = Number(h.invested ?? h.avgPrice * h.quantity);
    const currentValue = ltp * h.quantity;
    const unrealizedPnl = currentValue - invested;
    const change = t ? t.c : ltp - Number(h.prevClose ?? ltp);
    return {
      ...h,
      ltp,
      invested,
      currentValue,
      unrealizedPnl,
      unrealizedPnlPct: invested ? (unrealizedPnl / invested) * 100 : 0,
      dayPnl: change * h.quantity,
    };
  });
}

export function totals(holdings: Holding[]) {
  const invested = holdings.reduce((s, h) => s + h.invested, 0);
  const current = holdings.reduce((s, h) => s + h.currentValue, 0);
  const day = holdings.reduce((s, h) => s + h.dayPnl, 0);
  const pnl = current - invested;
  const prev = current - day;
  return { invested, current, pnl, pnlPct: invested ? (pnl / invested) * 100 : 0, day, dayPct: prev ? (day / prev) * 100 : 0 };
}
