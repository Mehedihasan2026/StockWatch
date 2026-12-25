package mehedi.stockwatch.notification;

import mehedi.stockwatch.entity.Currency;

import java.math.BigDecimal;

/** Immutable alert snapshot created only after checking an owned watchlist item. */
public record WatchlistAlert(
        Long userId,
        String ticker,
        Currency currency,
        BigDecimal targetPrice,
        BigDecimal currentPrice
) {
}
