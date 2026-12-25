import test from "node:test";
import assert from "node:assert/strict";
import { findExactStockMatch } from "../src/stockSearch.ts";

const nvda = { ticker: "NVDA", companyName: "NVIDIA Corporation", exchange: "NasdaqGS", quoteType: "EQUITY" };
const nvidiaGermany = { ...nvda, ticker: "NVD.DE", exchange: "XETRA" };
const nvidiaETF = { ticker: "NVDL", companyName: "GraniteShares 2x Long NVDA Daily ETF", exchange: "NasdaqGM", quoteType: "ETF" };

test("exact ticker resolves regardless of case, whitespace or result order", () => {
    assert.equal(findExactStockMatch([nvidiaETF, nvda], "ticker", " nvda ", "USD"), nvda);
});

test("company name resolves a unique match without a corporate suffix", () => {
    assert.equal(findExactStockMatch([nvidiaETF, nvda], "companyName", "nvidia", "USD"), nvda);
    assert.equal(findExactStockMatch([nvda], "companyName", "NVIDIA Corp.", "USD"), nvda);
});

test("USD prefers a unique US listing among identical company names", () => {
    assert.equal(findExactStockMatch([nvidiaGermany, nvda], "companyName", "NVIDIA", "USD"), nvda);
});

test("partial queries, ambiguous share classes and non-USD duplicate listings require a choice", () => {
    const goog = { ...nvda, ticker: "GOOG", companyName: "Alphabet Inc." };
    const googl = { ...goog, ticker: "GOOGL" };
    assert.equal(findExactStockMatch([nvda], "companyName", "Nvid", "USD"), undefined);
    assert.equal(findExactStockMatch([nvda], "ticker", "NVD", "USD"), undefined);
    assert.equal(findExactStockMatch([goog, googl], "companyName", "Alphabet", "USD"), undefined);
    assert.equal(findExactStockMatch([nvidiaGermany, nvda], "companyName", "NVIDIA", "EUR"), undefined);
    assert.equal(findExactStockMatch([], "ticker", "NVDA", "USD"), undefined);
});
