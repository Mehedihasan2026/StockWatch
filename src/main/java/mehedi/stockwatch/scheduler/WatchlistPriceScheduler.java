package mehedi.stockwatch.scheduler;

import mehedi.stockwatch.dto.WatchlistResponse;
import mehedi.stockwatch.market.MarketDataService;
import mehedi.stockwatch.market.MarketQuote;
import mehedi.stockwatch.notification.NotificationService;
import mehedi.stockwatch.service.WatchlistService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class WatchlistPriceScheduler {

    private static final Logger log = LoggerFactory.getLogger(WatchlistPriceScheduler.class);

    private final WatchlistService watchlistService;
    private final MarketDataService marketDataService;
    private final NotificationService notificationService;

    public WatchlistPriceScheduler(WatchlistService watchlistService, MarketDataService marketDataService,
                                   NotificationService notificationService) {
        this.watchlistService = watchlistService;
        this.marketDataService = marketDataService;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelay = 60000)
    public void checkWatchlistPrices() {
        Map<String, Optional<MarketQuote>> quotes = new HashMap<>();

        for (WatchlistResponse item : watchlistService.getItemsForMonitoring()) {
            try {
                // A ticker may occur in multiple users' watchlists or have multiple targets.
                quotes.computeIfAbsent(item.ticker(), this::getQuote).ifPresent(quote ->
                        watchlistService.checkAndUpdateAlert(item.id(), item.ticker(), quote)
                                .ifPresent(notificationService::sendWatchlistAlert));
            } catch (RuntimeException exception) {
                log.warn("Failed to process watchlist item {}", item.id(), exception);
            }
        }
    }

    private Optional<MarketQuote> getQuote(String ticker) {
        try {
            return Optional.ofNullable(marketDataService.getQuote(ticker));
        } catch (RuntimeException exception) {
            log.warn("Failed to retrieve watchlist quote for {}", ticker, exception);
            return Optional.empty();
        }
    }
}
