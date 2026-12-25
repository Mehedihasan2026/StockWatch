export interface AuthUser {
    id: number;
    email: string;
    displayName: string;
}

export interface LoginInput {
    email: string;
    password: string;
}

export interface RegisterInput {
    email: string;
    password: string;
    displayName: string;
}

export interface Stock {
    id: number;
    ticker: string;
    companyName: string;
    shares: number;
    buyPrice: number;
    totalCost?: number | null;
    currency: string;
    targetPrice: number;
    notes: string | null;
    alertEnabled: boolean;
    alertTriggered: boolean;
    lastAlertPrice: number | null;
    createdAt: string;
    updatedAt: string;
}

export interface CurrentPriceResponse {
    ticker: string;
    currentPrice: number;
    currency: string;
    lastUpdated: string | null;
    marketStatus: "OPEN" | "CLOSED" | "UNKNOWN";
    exchangeTimezone: string | null;
}

export interface DashboardStock extends Stock {
    currentPrice: number | null;
    lastUpdated: string | null;
    marketStatus: "OPEN" | "CLOSED" | "UNKNOWN" | null;
    exchangeTimezone: string | null;
}

export interface StockInput {
    ticker: string;
    companyName: string;
    shares: number;
    buyPrice: number;
    currency: "USD";
    targetPrice: number;
    notes: string;
    alertEnabled: boolean;
}

export interface PushSubscriptionPayload {
    endpoint: string;
    p256dh: string;
    auth: string;
}

export interface MarketMover {
    ticker: string;
    companyName: string;
    price: number | null;
    change: number | null;
    changePercent: number | null;
    volume: number | null;
    currency: string | null;
    exchange: string | null;
}

export interface StockSearchResult {
    ticker: string;
    companyName: string;
    exchange: string;
    quoteType: string;
}

export type WatchlistCurrency = "USD" | "EUR" | "DKK";

export interface WatchlistInput {
    ticker: string;
    companyName: string;
    targetPrice: number;
    currency: WatchlistCurrency;
    notes: string;
    alertEnabled: boolean;
}

export interface WatchlistItem extends Omit<WatchlistInput, "notes"> {
    id: number;
    notes: string | null;
    alertTriggered: boolean;
    currentPrice: number | null;
    quoteCurrency: string | null;
    quoteUpdatedAt: string | null;
    lastTriggeredAt: string | null;
    createdAt: string;
    updatedAt: string;
}

export interface PurchaseEntry {
    id: number;
    stockId: number | null;
    ticker: string;
    companyName: string;
    shares: number;
    unitPrice: number;
    totalCost: number;
    currency: string;
    entryType: "BUY" | "OPENING_BALANCE" | "ADJUSTMENT";
    recordedAt: string;
}
