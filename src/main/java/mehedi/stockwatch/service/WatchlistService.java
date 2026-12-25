package mehedi.stockwatch.service;

import mehedi.stockwatch.dto.WatchlistRequest;
import mehedi.stockwatch.dto.WatchlistResponse;
import mehedi.stockwatch.entity.User;
import mehedi.stockwatch.entity.WatchlistItem;
import mehedi.stockwatch.market.MarketQuote;
import mehedi.stockwatch.notification.WatchlistAlert;
import mehedi.stockwatch.repository.UserRepository;
import mehedi.stockwatch.repository.WatchlistRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
public class WatchlistService {

    private final WatchlistRepository repository;
    private final UserRepository userRepository;

    public WatchlistService(WatchlistRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<WatchlistResponse> list(String email) {
        Long userId = getUser(email, false).getId();
        return repository.findAllByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream().map(WatchlistResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public WatchlistResponse get(Long id, String email) {
        return repository.findByIdAndUserId(id, getUser(email, false).getId())
                .map(WatchlistResponse::from).orElseThrow(this::notFound);
    }

    @Transactional
    public WatchlistResponse create(WatchlistRequest request, String email) {
        Long userId = getUser(email, true).getId();
        String ticker = normalizeTicker(request.ticker());
        checkDuplicate(userId, ticker, request, null);
        WatchlistItem item = new WatchlistItem();
        item.setUserId(userId);
        item.setCreatedAt(Instant.now());
        applyRequest(item, ticker, request);
        return WatchlistResponse.from(repository.save(item));
    }

    @Transactional
    public WatchlistResponse update(Long id, WatchlistRequest request, String email) {
        Long userId = getUser(email, true).getId();
        WatchlistItem item = repository.findForUpdateByIdAndUserId(id, userId)
                .orElseThrow(this::notFound);
        String ticker = normalizeTicker(request.ticker());
        checkDuplicate(userId, ticker, request, id);
        applyRequest(item, ticker, request);
        return WatchlistResponse.from(repository.save(item));
    }

    @Transactional
    public void delete(Long id, String email) {
        Long userId = getUser(email, true).getId();
        WatchlistItem item = repository.findForUpdateByIdAndUserId(id, userId)
                .orElseThrow(this::notFound);
        repository.delete(item);
    }

    @Transactional(readOnly = true)
    public List<WatchlistResponse> getItemsForMonitoring() {
        return repository.findAll().stream().map(WatchlistResponse::from).toList();
    }

    /**
     * A price at or below target triggers once. A later quote above target
     * rearms the alert. Changing the target or re-enabling also rearms it.
     * The locked row is re-read because it may have changed during the quote request.
     */
    @Transactional
    public Optional<WatchlistAlert> checkAndUpdateAlert(Long id, String ticker, MarketQuote quote) {
        Optional<WatchlistItem> found = repository.findForUpdateById(id);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        WatchlistItem item = found.get();
        if (!item.getTicker().equals(ticker)) {
            return Optional.empty();
        }

        if (quote.lastUpdated() != null && item.getQuoteUpdatedAt() != null
                && quote.lastUpdated().isBefore(item.getQuoteUpdatedAt())) {
            return Optional.empty();
        }
        item.setQuoteCurrency(quote.currency());
        item.setQuoteUpdatedAt(quote.lastUpdated());

        // Never compare two different currencies or a missing/invalid quote.
        if (!item.getCurrency().name().equals(quote.currency())
                || quote.currentPrice() == null || quote.currentPrice().signum() <= 0) {
            item.setLastPrice(null);
            repository.save(item);
            return Optional.empty();
        }

        item.setLastPrice(quote.currentPrice());
        if (!item.isAlertEnabled() || quote.currentPrice().compareTo(item.getTargetPrice()) > 0) {
            item.setAlertTriggered(false);
        } else if (!item.isAlertTriggered()) {
            item.setAlertTriggered(true);
            item.setLastTriggeredAt(Instant.now());
            repository.save(item);
            return Optional.of(new WatchlistAlert(item.getUserId(), item.getTicker(),
                    item.getCurrency(), item.getTargetPrice(), quote.currentPrice()));
        }
        repository.save(item);
        return Optional.empty();
    }

    private void applyRequest(WatchlistItem item, String ticker, WatchlistRequest request) {
        boolean instrumentChanged = !Objects.equals(item.getTicker(), ticker)
                || item.getCurrency() != request.currency();
        boolean targetChanged = item.getTargetPrice() == null
                || item.getTargetPrice().compareTo(request.targetPrice()) != 0;
        if (instrumentChanged) {
            item.setLastPrice(null);
            item.setQuoteCurrency(null);
            item.setQuoteUpdatedAt(null);
        }
        if (instrumentChanged || targetChanged || item.isAlertEnabled() != request.alertEnabled()) {
            item.setAlertTriggered(false);
            item.setLastTriggeredAt(null);
        }
        item.setTicker(ticker);
        item.setCompanyName(request.companyName().trim());
        item.setTargetPrice(request.targetPrice());
        item.setCurrency(request.currency());
        item.setNotes(request.notes());
        item.setAlertEnabled(request.alertEnabled());
        item.setUpdatedAt(Instant.now());
    }

    private void checkDuplicate(Long userId, String ticker, WatchlistRequest request, Long existingId) {
        repository.findByUserIdAndTickerAndCurrencyAndTargetPrice(
                        userId, ticker, request.currency(), request.targetPrice())
                .filter(item -> !Objects.equals(item.getId(), existingId))
                .ifPresent(item -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "This watchlist target already exists.");
                });
    }

    private String normalizeTicker(String ticker) {
        return ticker.trim().toUpperCase(Locale.ROOT);
    }

    private User getUser(String email, boolean lock) {
        return (lock ? userRepository.findForUpdateByEmail(email)
                : userRepository.findByEmailIgnoreCase(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found."));
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist item not found.");
    }
}
