import { useCallback, useEffect, useRef, useState } from "react";
import { getPurchaseHistory } from "../api";
import type { PurchaseEntry } from "../types";

const LABELS: Record<PurchaseEntry["entryType"], string> = {
    BUY: "Purchase",
    OPENING_BALANCE: "Opening balance",
    ADJUSTMENT: "Holding correction"
};

function money(value: number, currency: string) {
    return new Intl.NumberFormat(undefined, {
        style: "currency", currency, minimumFractionDigits: 2, maximumFractionDigits: 4
    }).format(value);
}

export default function PurchaseHistoryPanel() {
    const [entries, setEntries] = useState<PurchaseEntry[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [filter, setFilter] = useState("");
    const requestId = useRef(0);

    const load = useCallback(async () => {
        const current = ++requestId.current;
        setLoading(true);
        setError(null);
        try {
            const result = await getPurchaseHistory();
            if (requestId.current === current) setEntries(result);
        } catch (error) {
            if (requestId.current === current) setError(error instanceof Error ? error.message : "Could not load history.");
        } finally {
            if (requestId.current === current) setLoading(false);
        }
    }, []);

    useEffect(() => {
        void load();
        return () => { requestId.current++; };
    }, [load]);

    const visible = entries.filter(entry => (entry.ticker + " " + entry.companyName)
        .toLowerCase().includes(filter.trim().toLowerCase()));

    return (
        <section className="purchase-history-panel">
            <div className="section-heading feature-heading">
                <div><h2>Purchase history</h2><p>Recorded purchases and holding corrections.</p></div>
                <button className="secondary-button" type="button" disabled={loading} onClick={() => void load()}>Refresh</button>
            </div>
            <p className="watchlist-hint">Opening balances represent holdings already present when history was introduced. Their original purchase dates are not known. Corrections replace a holding snapshot and are not extra purchases.</p>
            {error && <div className="error" role="alert">{error}</div>}
            <div className="stock-form-section history-section">
                <label className="history-filter">
                    Filter by ticker or company
                    <input type="search" value={filter} placeholder="Search history" onChange={event => setFilter(event.target.value)} />
                </label>
                {loading ? <div className="empty">Loading purchase history...</div> : visible.length === 0 ?
                    <div className="empty">{entries.length === 0 ? "No recorded purchases yet." : "No matching entries."}</div> :
                    <div className="history-table-wrapper">
                        <table className="history-table">
                            <thead><tr><th>Recorded</th><th>Ticker</th><th>Type</th><th>Shares</th><th>Price / share</th><th>Cost</th></tr></thead>
                            <tbody>
                                {visible.map(entry => <tr key={entry.id}>
                                    <td>{new Date(entry.recordedAt).toLocaleString()}</td>
                                    <td><strong>{entry.ticker}</strong><small>{entry.companyName}{entry.stockId === null ? " · Holding removed" : ""}</small></td>
                                    <td><span className="badge">{LABELS[entry.entryType]}</span></td>
                                    <td>{entry.shares}</td><td>{money(Number(entry.unitPrice), entry.currency)}</td>
                                    <td>{money(Number(entry.totalCost), entry.currency)}</td>
                                </tr>)}
                            </tbody>
                        </table>
                    </div>}
            </div>
        </section>
    );
}
