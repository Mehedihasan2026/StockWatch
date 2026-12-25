package mehedi.stockwatch.scheduler;

import mehedi.stockwatch.dto.WatchlistResponse;
import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.entity.WatchlistItem;
import mehedi.stockwatch.market.MarketDataException;
import mehedi.stockwatch.market.MarketDataService;
import mehedi.stockwatch.market.MarketQuote;
import mehedi.stockwatch.notification.NotificationService;
import mehedi.stockwatch.notification.WatchlistAlert;
import mehedi.stockwatch.service.WatchlistService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

class WatchlistPriceSchedulerTest {

    @Test
    void shouldFetchEachTickerOnceAndContinueAfterFailedQuote() {
        WatchlistService service = mock(WatchlistService.class);
        MarketDataService market = mock(MarketDataService.class);
        NotificationService notifications = mock(NotificationService.class);
        WatchlistPriceScheduler scheduler = new WatchlistPriceScheduler(service, market, notifications);

        when(service.getItemsForMonitoring()).thenReturn(List.of(
                item(1L, "BAD"), item(2L, "BAD"), item(3L, "NVDA"), item(4L, "NVDA")));
        when(market.getQuote("BAD")).thenThrow(new MarketDataException("Unavailable"));
        MarketQuote quote = new MarketQuote(new BigDecimal("100"), Instant.now(), "OPEN", null, "USD");
        when(market.getQuote("NVDA")).thenReturn(quote);
        WatchlistAlert alert = new WatchlistAlert(42L, "NVDA", Currency.USD,
                new BigDecimal("150"), quote.currentPrice());
        when(service.checkAndUpdateAlert(3L, "NVDA", quote)).thenReturn(Optional.of(alert));
        when(service.checkAndUpdateAlert(4L, "NVDA", quote)).thenReturn(Optional.empty());

        scheduler.checkWatchlistPrices();

        verify(market).getQuote("BAD");
        verify(market).getQuote("NVDA");
        verify(notifications).sendWatchlistAlert(alert);
        verifyNoMoreInteractions(notifications);
    }

    private WatchlistResponse item(Long id, String ticker) {
        WatchlistItem item = new WatchlistItem();
        item.setId(id);
        item.setTicker(ticker);
        item.setCurrency(Currency.USD);
        item.setTargetPrice(new BigDecimal("150"));
        return WatchlistResponse.from(item);
    }
}
