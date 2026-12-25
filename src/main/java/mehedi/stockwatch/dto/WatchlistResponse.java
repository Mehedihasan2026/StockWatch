package mehedi.stockwatch.dto;

import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.entity.WatchlistItem;

import java.math.BigDecimal;
import java.time.Instant;

public record WatchlistResponse(
        Long id,
        String ticker,
        String companyName,
        BigDecimal targetPrice,
        Currency currency,
        String notes,
        boolean alertEnabled,
        boolean alertTriggered,
        BigDecimal currentPrice,
        String quoteCurrency,
        Instant quoteUpdatedAt,
        Instant lastTriggeredAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static WatchlistResponse from(WatchlistItem item) {
        return new WatchlistResponse(
                item.getId(), item.getTicker(), item.getCompanyName(), item.getTargetPrice(),
                item.getCurrency(), item.getNotes(), item.isAlertEnabled(), item.isAlertTriggered(),
                item.getLastPrice(), item.getQuoteCurrency(), item.getQuoteUpdatedAt(),
                item.getLastTriggeredAt(), item.getCreatedAt(), item.getUpdatedAt()
        );
    }
}
