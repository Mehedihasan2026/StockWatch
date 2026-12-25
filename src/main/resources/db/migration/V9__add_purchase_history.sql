ALTER TABLE stocks
    ADD COLUMN total_cost DECIMAL(22, 4) NULL;

UPDATE stocks
SET total_cost = shares * buy_price;

CREATE TABLE stock_purchase_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    stock_id BIGINT NULL,
    ticker VARCHAR(20) NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    shares INT NOT NULL,
    unit_price DECIMAL(12, 4) NOT NULL,
    total_cost DECIMAL(22, 4) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    entry_type VARCHAR(20) NOT NULL,
    recorded_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX ix_purchase_history_user_date (user_id, recorded_at, id),
    CONSTRAINT fk_purchase_history_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_purchase_history_stock FOREIGN KEY (stock_id)
        REFERENCES stocks(id) ON DELETE SET NULL,
    CONSTRAINT chk_purchase_history_shares CHECK (shares > 0),
    CONSTRAINT chk_purchase_history_price CHECK (unit_price > 0),
    CONSTRAINT chk_purchase_history_cost CHECK (total_cost > 0),
    CONSTRAINT chk_purchase_history_type CHECK (entry_type IN ('BUY', 'OPENING_BALANCE', 'ADJUSTMENT'))
);

-- Existing holdings do not contain individual purchase dates or lots.
INSERT INTO stock_purchase_history
    (user_id, stock_id, ticker, company_name, shares, unit_price, total_cost, currency, entry_type, recorded_at)
SELECT user_id, id, ticker, company_name, shares, buy_price, total_cost, currency, 'OPENING_BALANCE', UTC_TIMESTAMP(6)
FROM stocks
WHERE user_id IS NOT NULL;
