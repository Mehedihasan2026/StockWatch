CREATE TABLE watchlist_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    ticker VARCHAR(20) NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    target_price DECIMAL(12, 4) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    notes TEXT,
    alert_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    alert_triggered BOOLEAN NOT NULL DEFAULT FALSE,
    last_price DECIMAL(22, 8),
    quote_currency VARCHAR(12),
    quote_updated_at DATETIME(6),
    last_triggered_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_watchlist_target (user_id, ticker, currency, target_price),
    CONSTRAINT fk_watchlist_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_watchlist_target CHECK (target_price > 0),
    CONSTRAINT chk_watchlist_currency CHECK (currency IN ('USD', 'EUR', 'DKK'))
);
