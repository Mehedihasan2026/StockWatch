import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";
import { deleteWatchlistItem, getWatchlist, saveWatchlistItem, searchStocks } from "../api";
import { findExactStockMatch, type StockSearchField } from "../stockSearch";
import type { StockSearchResult, WatchlistCurrency, WatchlistInput, WatchlistItem } from "../types";

type FormState = Omit<WatchlistInput, "targetPrice"> & { targetPrice: string };

const EMPTY_FORM: FormState = {
    ticker: "", companyName: "", targetPrice: "", currency: "USD", notes: "", alertEnabled: true
};

function inputFromItem(item: WatchlistItem): WatchlistInput {
    return {
        ticker: item.ticker, companyName: item.companyName, targetPrice: Number(item.targetPrice),
        currency: item.currency, notes: item.notes ?? "", alertEnabled: item.alertEnabled
    };
}

function money(value: number, currency: string) {
    return new Intl.NumberFormat(undefined, {
        style: "currency", currency, minimumFractionDigits: 2, maximumFractionDigits: 4
    }).format(value);
}

function formatTime(value: string) {
    return new Date(value).toLocaleString();
}

function errorMessage(error: unknown) {
    return error instanceof Error ? error.message : "Something went wrong. Please try again.";
}

export default function WatchlistPanel({ notificationEnabled }: { notificationEnabled: boolean }) {
    const [items, setItems] = useState<WatchlistItem[]>([]);
    const [form, setForm] = useState<FormState>(EMPTY_FORM);
    const [editingId, setEditingId] = useState<number | undefined>();
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [message, setMessage] = useState<string | null>(null);
    const [suggestions, setSuggestions] = useState<StockSearchResult[]>([]);
    const [lookup, setLookup] = useState<{ field: StockSearchField; query: string; currency: WatchlistCurrency; id: number } | null>(null);
    const [searchStatus, setSearchStatus] = useState<"idle" | "loading" | "empty" | "error">("idle");
    const [focusedField, setFocusedField] = useState<StockSearchField | null>(null);
    const lookupId = useRef(0);
    const confirmedStock = useRef(false);
    const requestId = useRef(0);

    const load = useCallback(async () => {
        const current = ++requestId.current;
        try {
            const result = await getWatchlist();
            if (requestId.current === current) {
                setItems(result);
                setError(null);
            }
        } catch (error) {
            if (requestId.current === current) setError(errorMessage(error));
        } finally {
            if (requestId.current === current) setLoading(false);
        }
    }, []);

    useEffect(() => {
        void load();
        const interval = window.setInterval(() => void load(), 60_000);
        return () => {
            window.clearInterval(interval);
            requestId.current++;
        };
    }, [load]);

    const clearLookup = useCallback(() => {
        lookupId.current++;
        setLookup(null);
        setSuggestions([]);
        setSearchStatus("idle");
    }, []);

    const selectStock = useCallback((stock: StockSearchResult) => {
        clearLookup();
        confirmedStock.current = true;
        setForm(current => ({ ...current, ticker: stock.ticker, companyName: stock.companyName }));
    }, [clearLookup]);

    function changeStockField(field: StockSearchField, value: string) {
        const next = field === "ticker" ? value.toUpperCase() : value;
        const otherField = field === "ticker" ? "companyName" : "ticker";
        const clearOther = confirmedStock.current;
        confirmedStock.current = false;
        setForm(current => ({ ...current, [field]: next, ...(clearOther ? { [otherField]: "" } : {}) }));

        clearLookup();
        setFocusedField(field);
        if (next.trim()) {
            setSearchStatus("loading");
            setLookup({ field, query: next.trim(), currency: form.currency, id: lookupId.current });
        }
    }

    useEffect(() => {
        if (!lookup) return;
        let cancelled = false;
        const isCurrent = () => !cancelled && lookupId.current === lookup.id;
        const timer = window.setTimeout(async () => {
            try {
                const results = await searchStocks(lookup.query, 10);
                if (!isCurrent()) return;

                const match = findExactStockMatch(results, lookup.field, lookup.query, lookup.currency);
                if (match) {
                    selectStock(match);
                } else {
                    setSuggestions(results);
                    setSearchStatus(results.length ? "idle" : "empty");
                }
            } catch {
                if (isCurrent()) setSearchStatus("error");
            }
        }, 350);

        return () => { cancelled = true; window.clearTimeout(timer); };
    }, [lookup, selectStock]);

    function resetForm() {
        clearLookup();
        confirmedStock.current = false;
        setFocusedField(null);
        setEditingId(undefined);
        setForm(EMPTY_FORM);
    }

    function renderSearchField(field: StockSearchField, label: string, placeholder: string, maxLength: number) {
        const showResults = focusedField === field && lookup?.field === field;
        return (
            <div className="ticker-search-field"
                onFocus={() => setFocusedField(field)}
                onBlur={event => {
                    if (!event.currentTarget.contains(event.relatedTarget)) setFocusedField(null);
                }}
                onKeyDown={event => {
                    if (event.key === "Escape") setFocusedField(null);
                }}>
                <label>
                    {label}
                    <input required maxLength={maxLength} autoComplete="off"
                        placeholder={placeholder} value={form[field]}
                        aria-describedby={showResults && searchStatus !== "idle" ? `watchlist-${field}-status` : undefined}
                        onChange={event => changeStockField(field, event.target.value)} />
                </label>
                {showResults && searchStatus !== "idle" &&
                    <small id={`watchlist-${field}-status`} className="watchlist-hint" role="status">
                        {searchStatus === "loading" ? "Searching..." :
                            searchStatus === "empty" ? "No matches. You can enter the stock manually." :
                                "Search unavailable. You can enter the stock manually."}
                    </small>}
                {showResults && suggestions.length > 0 &&
                    <div className="ticker-search-results" aria-label="Matching stocks">
                        {suggestions.map(stock =>
                            <button key={stock.ticker + stock.exchange} type="button" className="ticker-search-result"
                                onClick={() => selectStock(stock)}>
                                <div><strong>{stock.ticker}</strong><span>{stock.companyName}</span></div>
                                <small>{stock.exchange}</small>
                            </button>
                        )}
                    </div>}
            </div>
        );
    }

    async function submit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        clearLookup();
        setSaving(true);
        setError(null);
        setMessage(null);
        try {
            const targetPrice = Number(form.targetPrice);
            if (!Number.isFinite(targetPrice) || targetPrice <= 0) throw new Error("Enter a positive target price.");
            await saveWatchlistItem({
                ...form, ticker: form.ticker.trim().toUpperCase(), companyName: form.companyName.trim(),
                targetPrice, notes: form.notes.trim()
            }, editingId);
            setMessage(editingId === undefined ? "Buy target added." : "Buy target updated.");
            resetForm();
            await load();
        } catch (error) {
            setError(errorMessage(error));
        } finally {
            setSaving(false);
        }
    }

    async function toggle(item: WatchlistItem) {
        setSaving(true);
        setError(null);
        setMessage(null);
        try {
            await saveWatchlistItem({ ...inputFromItem(item), alertEnabled: !item.alertEnabled }, item.id);
            setMessage(item.alertEnabled ? "Alert paused." : "Alert enabled.");
            await load();
        } catch (error) {
            setError(errorMessage(error));
        } finally {
            setSaving(false);
        }
    }

    async function remove(item: WatchlistItem) {
        if (!window.confirm(`Remove ${item.ticker} buy target?`)) return;
        setSaving(true);
        setError(null);
        setMessage(null);
        try {
            await deleteWatchlistItem(item.id);
            if (editingId === item.id) resetForm();
            setMessage("Buy target removed.");
            await load();
        } catch (error) {
            setError(errorMessage(error));
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className="watchlist-panel">
            <div className="section-heading feature-heading">
                <div>
                    <h2>Watchlist</h2>
                    <p>Get a notification when a stock reaches or falls below your buy target.</p>
                </div>
                <button className="secondary-button" type="button" onClick={() => void load()}>Refresh</button>
            </div>
            {!notificationEnabled && <p className="watchlist-hint">Enable browser notifications above to receive push alerts on this device.</p>}
            {error && <div className="error" role="alert">{error}</div>}
            {message && <div className="success" role="status">{message}</div>}

            <section className="stock-form-section">
                <div className="section-heading">
                    <div><h2>{editingId === undefined ? "Add buy target" : "Edit buy target"}</h2></div>
                    {editingId !== undefined && <button className="text-button" type="button" onClick={resetForm}>Cancel edit</button>}
                </div>
                <form className="stock-form watchlist-form" onSubmit={submit}>
                    {renderSearchField("ticker", "Ticker", "e.g. NVDA", 20)}
                    {renderSearchField("companyName", "Company name", "e.g. NVIDIA", 255)}
                    <label>
                        Buy target
                        <input type="number" required min="0.0001" max="99999999.9999" step="0.0001"
                            value={form.targetPrice} onChange={event => setForm(current => ({ ...current, targetPrice: event.target.value }))} />
                    </label>
                    <label>
                        Quote currency
                        <select value={form.currency}
                            onChange={event => {
                                const currency = event.target.value as WatchlistCurrency;
                                setForm(current => ({ ...current, currency }));
                                if (lookup) {
                                    clearLookup();
                                    setSearchStatus("loading");
                                    setLookup({ ...lookup, currency, id: lookupId.current });
                                }
                            }}>
                            <option value="USD">USD</option><option value="EUR">EUR</option><option value="DKK">DKK</option>
                        </select>
                    </label>
                    <label className="notes-field">
                        Notes
                        <textarea rows={2} maxLength={2000} placeholder="Optional" value={form.notes}
                            onChange={event => setForm(current => ({ ...current, notes: event.target.value }))} />
                    </label>
                    <label className="checkbox-label">
                        <input type="checkbox" checked={form.alertEnabled}
                            onChange={event => setForm(current => ({ ...current, alertEnabled: event.target.checked }))} />
                        Enable below-target alert
                    </label>
                    <button className="submit-button" type="submit" disabled={saving}>
                        {saving ? "Saving..." : editingId === undefined ? "Add buy target" : "Save changes"}
                    </button>
                </form>
            </section>

            {loading ? <div className="empty">Loading watchlist...</div> : items.length === 0 ?
                <div className="empty">Your watchlist is empty. Add a ticker and a buy target to get started.</div> :
                <div className="stock-grid">
                    {items.map(item => {
                        const currentPrice = item.currentPrice === null ? null : Number(item.currentPrice);
                        const target = Number(item.targetPrice);
                        const reached = currentPrice !== null && currentPrice <= target;
                        const distance = currentPrice !== null && currentPrice > target ?
                            ((currentPrice - target) / currentPrice) * 100 : null;
                        const mismatch = item.quoteCurrency !== null && item.quoteCurrency !== item.currency;
                        return (
                            <article className="stock-card" key={item.id}>
                                <div className="stock-heading">
                                    <div><h2>{item.ticker}</h2><span>{item.companyName}</span></div>
                                    <button type="button" className={item.alertEnabled ? "badge active alert-badge-button" : "badge alert-badge-button"}
                                        disabled={saving} onClick={() => void toggle(item)}
                                        title="Enable or pause this alert">{item.alertEnabled ? "Alert On" : "Alert Off"}</button>
                                </div>
                                <div className="current-price">
                                    <span>Last market price</span>
                                    <strong>{currentPrice === null ? "Unavailable" : money(currentPrice, item.currency)}</strong>
                                    <small className="last-updated">
                                        {mismatch ? `Quote is in ${item.quoteCurrency}; target currency must match.` : item.quoteUpdatedAt ?
                                            `Quote time: ${formatTime(item.quoteUpdatedAt)}` : currentPrice !== null ? "Provider timestamp unavailable" : "Waiting for a matching quote"}
                                    </small>
                                </div>
                                <div className="watchlist-stats">
                                    <div><span>Buy target</span><strong>{money(target, item.currency)}</strong></div>
                                    <div><span>Status</span><strong className={reached ? "positive" : ""}>
                                        {reached ? "Target reached" : distance !== null ? `${distance.toFixed(2)}% drop needed` : "Waiting"}
                                    </strong></div>
                                </div>
                                {item.alertEnabled && item.alertTriggered && <p className="triggered">Alert triggered · rearms when price rises above target</p>}
                                {item.lastTriggeredAt && <p className="last-updated">Last triggered: {formatTime(item.lastTriggeredAt)}</p>}
                                {item.notes && <p className="notes">{item.notes}</p>}
                                <div className="card-actions">
                                    <button className="edit-button" type="button" disabled={saving} onClick={() => {
                                        clearLookup();
                                        confirmedStock.current = true;
                                        setFocusedField(null);
                                        setEditingId(item.id);
                                        setForm({ ...inputFromItem(item), targetPrice: String(item.targetPrice) });
                                        window.scrollTo({ top: 0, behavior: "smooth" });
                                    }}>Edit</button>
                                    <button className="delete-button" type="button" disabled={saving} onClick={() => void remove(item)}>Remove</button>
                                </div>
                            </article>
                        );
                    })}
                </div>}
        </section>
    );
}
