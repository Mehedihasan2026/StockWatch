package mehedi.stockwatch.service;

import mehedi.stockwatch.dto.WatchlistRequest;
import mehedi.stockwatch.dto.WatchlistResponse;
import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.entity.User;
import mehedi.stockwatch.entity.WatchlistItem;
import mehedi.stockwatch.market.MarketQuote;
import mehedi.stockwatch.notification.WatchlistAlert;
import mehedi.stockwatch.repository.UserRepository;
import mehedi.stockwatch.repository.WatchlistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WatchlistServiceTest {
    private WatchlistRepository repository;
    private UserRepository users;
    private WatchlistService service;

    @BeforeEach
    void setUp() {
        repository = mock(WatchlistRepository.class);
        users = mock(UserRepository.class);
        service = new WatchlistService(repository, users);
    }

    @Test
    void shouldTriggerAtOrBelowTargetOnlyOnceUntilPriceRecovers() {
        WatchlistItem item = monitoredItem();
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("151", "USD")).isEmpty());
        WatchlistAlert alert = service.checkAndUpdateAlert(1L, "NVDA", quote("150", "USD")).orElseThrow();
        assertEquals(42L, alert.userId());
        assertEquals(new BigDecimal("150"), alert.targetPrice());
        assertTrue(item.isAlertTriggered());
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("145", "USD")).isEmpty());
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("151", "USD")).isEmpty());
        assertFalse(item.isAlertTriggered());
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("149", "USD")).isPresent());
    }

    @Test
    void shouldNotNotifyWhenDisabledOrCurrencyDoesNotMatch() {
        WatchlistItem item = monitoredItem();
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("100", "EUR")).isEmpty());
        assertNull(item.getLastPrice());
        assertFalse(item.isAlertTriggered());
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("100", null)).isEmpty());
        item.setAlertEnabled(false);
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", quote("100", "USD")).isEmpty());
        assertEquals(new BigDecimal("100"), item.getLastPrice());
    }

    @Test
    void shouldIgnoreQuoteForDeletedOrRenamedItem() {
        WatchlistItem item = monitoredItem();
        assertTrue(service.checkAndUpdateAlert(1L, "MSFT", quote("100", "USD")).isEmpty());
        assertNull(item.getLastPrice());
        assertTrue(service.checkAndUpdateAlert(999L, "NVDA", quote("100", "USD")).isEmpty());
        verify(repository, never()).save(any());
    }

    @Test
    void shouldIgnoreOlderMarketQuote() {
        WatchlistItem item = monitoredItem();
        Instant newer = Instant.parse("2026-12-24T12:00:00Z");
        item.setQuoteUpdatedAt(newer);
        item.setLastPrice(new BigDecimal("160"));
        MarketQuote oldQuote = new MarketQuote(new BigDecimal("100"), newer.minusSeconds(60), "OPEN", null, "USD");
        assertTrue(service.checkAndUpdateAlert(1L, "NVDA", oldQuote).isEmpty());
        assertEquals(new BigDecimal("160"), item.getLastPrice());
    }

    @Test
    void shouldCreateMultipleDistinctTargetsAndScopeReadsToOwner() {
        owner();
        when(repository.save(any(WatchlistItem.class))).thenAnswer(invocation -> {
            WatchlistItem item = invocation.getArgument(0);
            item.setId(1L);
            return item;
        });
        WatchlistResponse item = service.create(request("150", true), "owner@example.com");
        assertEquals("NVDA", item.ticker());
        assertEquals(new BigDecimal("150"), item.targetPrice());
        assertTrue(item.alertEnabled());
        WatchlistResponse second = service.create(request("140", true), "owner@example.com");
        assertEquals(new BigDecimal("140"), second.targetPrice());
        verify(repository, times(2)).save(any(WatchlistItem.class));
        when(repository.findAllByUserIdOrderByCreatedAtDescIdDesc(42L)).thenReturn(List.of());
        assertTrue(service.list("owner@example.com").isEmpty());
        verify(repository).findAllByUserIdOrderByCreatedAtDescIdDesc(42L);
    }

    @Test
    void shouldRejectDuplicateTarget() {
        owner();
        WatchlistItem existing = monitoredItem();
        when(repository.findByUserIdAndTickerAndCurrencyAndTargetPrice(42L, "NVDA", Currency.USD,
                new BigDecimal("150"))).thenReturn(Optional.of(existing));
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(request("150", true), "owner@example.com"));
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void shouldNotAccessAnotherUsersItem() {
        owner();
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.get(99L, "owner@example.com")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.update(99L, request("150", true), "owner@example.com")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.delete(99L, "owner@example.com")).getStatusCode());
        verify(repository, never()).save(any());
        verify(repository, never()).delete(any());
    }

    @Test
    void shouldRearmAfterTargetChangeAndPreserveLastQuote() {
        owner();
        WatchlistItem item = monitoredItem();
        item.setAlertTriggered(true);
        item.setLastPrice(new BigDecimal("140"));
        when(repository.findForUpdateByIdAndUserId(1L, 42L)).thenReturn(Optional.of(item));
        when(repository.save(item)).thenReturn(item);
        WatchlistResponse updated = service.update(1L, request("145", true), "owner@example.com");
        assertFalse(updated.alertTriggered());
        assertEquals(new BigDecimal("140"), updated.currentPrice());
    }

    private void owner() {
        User user = new User();
        user.setId(42L);
        when(users.findForUpdateByEmail("owner@example.com")).thenReturn(Optional.of(user));
        when(users.findByEmailIgnoreCase("owner@example.com")).thenReturn(Optional.of(user));
    }

    private WatchlistItem monitoredItem() {
        WatchlistItem item = new WatchlistItem();
        item.setId(1L);
        item.setUserId(42L);
        item.setTicker("NVDA");
        item.setCompanyName("NVIDIA");
        item.setCurrency(Currency.USD);
        item.setTargetPrice(new BigDecimal("150"));
        item.setAlertEnabled(true);
        when(repository.findForUpdateById(1L)).thenReturn(Optional.of(item));
        return item;
    }

    private MarketQuote quote(String price, String currency) {
        return new MarketQuote(new BigDecimal(price), Instant.now(), "OPEN", null, currency);
    }

    private WatchlistRequest request(String target, boolean enabled) {
        return new WatchlistRequest(" nvda ", "NVIDIA", new BigDecimal(target), Currency.USD, null, enabled);
    }
}
