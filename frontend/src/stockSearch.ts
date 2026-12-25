import type { StockSearchResult, WatchlistCurrency } from "./types";

export type StockSearchField = "ticker" | "companyName";

function normalizeCompanyName(value: string) {
    return value.toLowerCase().replace(/[^\p{L}\p{N}]+/gu, " ").trim()
        .replace(/(?:\s+(?:corporation|corp|incorporated|inc|limited|ltd|plc|company|co))+$/, "");
}

function isUSListing(stock: StockSearchResult) {
    return /^(nasdaq|nyse|amex|nyse arca|nyse american|cboe|bats|nms|ngm|ncm|nyq|ase|pcx)(?:\b|gs|gm|cm)/i.test(stock.exchange);
}

/** Resolve only exact matches; ambiguous names remain choices for the user. */
export function findExactStockMatch(
    results: StockSearchResult[], field: StockSearchField, query: string, currency: WatchlistCurrency
): StockSearchResult | undefined {
    if (field === "ticker") {
        return results.find(stock => stock.ticker.toUpperCase() === query.trim().toUpperCase());
    }

    const name = normalizeCompanyName(query);
    if (!name) return undefined;
    const matches = results.filter(stock => normalizeCompanyName(stock.companyName) === name);
    const unique = [...new Map(matches.map(stock => [stock.ticker.toUpperCase(), stock])).values()];
    if (unique.length === 1) return unique[0];

    // The form defaults to USD: prefer a single US listing over foreign listings.
    // Multiple US share classes still require an explicit choice.
    if (currency === "USD") {
        const usListings = unique.filter(isUSListing);
        if (usListings.length === 1) return usListings[0];
    }
    return undefined;
}
