// Shapes returned by the MarketX API (see docs: API Contracts). Money and prices arrive as JSON numbers.

export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number; }

export interface ApiError {
  status: number; code: string; message: string; path?: string;
  fieldErrors?: { field: string; message: string }[];
}

export interface User {
  id: number; fullName: string; email: string; mobile: string; dateOfBirth: string;
  roles: string[]; kycStatus: 'PENDING' | 'SUBMITTED' | 'VERIFIED' | 'REJECTED'; panMasked: string | null;
  status: string; createdAt: string;
}

export interface TokenResponse { accessToken: string; tokenType: string; expiresIn: number; user: User; }

export interface KycStatus { status: string; panMasked: string | null; submittedAt: string | null; verifiedAt: string | null; }

export interface MarketStatus {
  status: 'OPEN' | 'CLOSED' | 'PRE_OPEN'; mode: string; override: string; tradeDate: string;
  sessionOpen: boolean; nextOpen: string | null; serverTime: string;
}

export interface StockQuote {
  symbol: string; name: string; sector: string; logoColor: string; status: string;
  ltp: number; change: number; changePct: number; open: number; high: number; low: number; prevClose: number; volume: number;
}

export interface StockDetail extends StockQuote {
  haltReason: string | null; description: string | null; faceValue: number; totalShares: number; marketCap: number;
  turnover: number; circuitLow: number; circuitHigh: number; week52High: number; week52Low: number;
  volatility: string; circuitPct: number; listedOn: string | null; marketStatus: string; asOf: string;
}

/** compact tick on /topic/prices */
export interface Tick { s: string; p: number; c: number; cp: number; v: number; h: number; l: number; o: number; }

export interface Candle { t: number; o: number; h: number; l: number; c: number; v: number; }
export interface CandleSeries { symbol: string; range: string; interval: string; candles: Candle[]; }
export interface Movers { gainers: StockQuote[]; losers: StockQuote[]; active: StockQuote[]; }

export interface Wallet { userId: number; total: number; blocked: number; available: number; currency: string; updatedAt: string | null; }
export interface LedgerEntry {
  id: number; type: string; amount: number; totalAfter: number; blockedAfter: number; availableAfter: number;
  reference: string; description: string; createdAt: string;
}

export interface Charges { brokerage: number; stt: number; exchange: number; gst: number; stamp: number; total: number; }
export interface OrderPreview {
  symbol: string; name: string; side: 'BUY' | 'SELL'; quantity: number; ltp: number; estimatedValue: number;
  charges: Charges; estimatedTotal: number; amountToBlock: number | null; availableBalance: number | null;
  availableQuantity: number | null; marketStatus: string; canPlace: boolean; reasonCode: string | null; message: string | null;
}
export interface Order {
  id: number; symbol: string; side: 'BUY' | 'SELL'; orderType: string; quantity: number; status: string;
  reasonCode: string | null; reasonMessage: string | null; quotePrice: number | null; fillPrice: number | null;
  grossAmount: number | null; charges: Charges | null; netAmount: number | null; tradeDate: string;
  placedAt: string; executedAt: string | null; userId: number;
}
export interface OrderDetail { order: Order; events: { fromStatus: string | null; toStatus: string; detail: string; at: string }[]; }
export interface OrderStats {
  tradeDate: string; byStatus: Record<string, number>; total: number; tradedValue: number; activeTraders: number;
  topTraded: { symbol: string; value: number; quantity: number }[];
}

export interface Holding {
  symbol: string; name: string; sector: string | null; quantity: number; lockedQuantity: number; avgPrice: number;
  ltp: number; prevClose: number; invested: number; currentValue: number; unrealizedPnl: number;
  unrealizedPnlPct: number; dayPnl: number;
}
export interface PortfolioSummary {
  invested: number; currentValue: number; unrealizedPnl: number; unrealizedPnlPct: number; dayPnl: number;
  realizedPnlFy: number; financialYear: string; holdingsCount: number;
}
export interface Realized {
  orderId: number; symbol: string; quantity: number; avgBuyPrice: number; sellPrice: number; charges: number;
  realizedPnl: number; soldAt: string;
}
export interface Allocation { sector: string; value: number; pct: number; }
export interface WatchItem { symbol: string; name: string; ltp: number | null; change: number | null; changePct: number | null; }
export interface Watchlist { id: number; name: string; items: WatchItem[]; }

export interface Ipo {
  id: number; symbol: string; companyName: string; sector: string | null; description: string | null;
  priceBandLow: number; priceBandHigh: number; lotSize: number; minInvestment: number; maxLots: number;
  sharesOffered: number; issueSize: number; openDate: string; closeDate: string; allotmentDate: string;
  listingDate: string; issuePrice: number | null; listingPrice: number | null; listingGainPct: number | null;
  status: string; subscription: { lotsOffered: number; lotsBid: number; times: number; applicants: number };
}
export interface IpoBid {
  bidId: number; ipoId: number; symbol: string; companyName: string; ipoStatus: string; userId: number; lots: number;
  shares: number; bidPrice: number; cutOff: boolean; blockedAmount: number; status: string;
  allotment: { lotsAllotted: number; sharesAllotted: number; amountDebited: number; amountReleased: number; allottedAt: string } | null;
  createdAt: string;
}

export interface AppNotification {
  id: number; type: string; title: string; message: string; link: string | null; read: boolean; createdAt: string;
}

export interface Company {
  id: number; symbol: string; name: string; sector: string; faceValue: number; totalShares: number;
  description: string | null; logoColor: string; status: string; basePrice: number | null; volatility: string;
  circuitPct: number; haltReason: string | null; listedOn: string | null; ltp: number | null;
}
export interface Holiday { date: string; name: string; }
export interface JobRun {
  id: number; jobName: string; runKey: string; status: string; recordsIn: number; recordsOut: number;
  errorCount: number; errorDetail: string | null; outputFile: string | null; startedAt: string; finishedAt: string | null;
}
export interface ReportFile { name: string; sizeBytes: number; modifiedAt: string; }
export interface ContractNote {
  id: number; tradeDate: string; tradeCount: number; buyValue: number; sellValue: number; totalCharges: number; createdAt: string;
}
export interface UserStats { investors: number; admins: number; kycVerified: number; }
