package mehedi.stockwatch.service;

import mehedi.stockwatch.dto.CreateStockRequest;
import mehedi.stockwatch.dto.StockResponse;
import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.entity.Stock;
import mehedi.stockwatch.entity.User;
import mehedi.stockwatch.market.MarketDataService;
import mehedi.stockwatch.repository.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import mehedi.stockwatch.repository.UserRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StockServiceTest {


    private StockService stockService;
    private StockRepository stockRepository;
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {

        stockRepository =
                mock(StockRepository.class);

        MarketDataService marketDataService =
                mock(MarketDataService.class);

        userRepository =
                mock(UserRepository.class);

        stockService =
                new StockService(
                        stockRepository,
                        marketDataService,
                        userRepository
                );
    }

    @Test
    void shouldTriggerAlert_whenPriceFirstReachesTarget() {

        StockResponse stock = createStock(
                new BigDecimal("1096.00"),
                null
        );

        boolean result = stockService.shouldTriggerAlert(
                stock,
                new BigDecimal("1096.00")
        );

        assertTrue(result);
    }

    @Test
    void shouldNotTriggerAlert_whenPriceIsBelowTarget() {

        StockResponse stock = createStock(
                new BigDecimal("1096.00"),
                null
        );

        boolean result = stockService.shouldTriggerAlert(
                stock,
                new BigDecimal("1095.00")
        );

        assertFalse(result);
    }

    @Test
    void shouldNotTriggerAlert_whenPriceMovementIsLessThanOnePercent() {

        StockResponse stock = createStock(
                new BigDecimal("1096.00"),
                new BigDecimal("1096.00")
        );

        boolean result = stockService.shouldTriggerAlert(
                stock,
                new BigDecimal("1100.00")
        );

        assertFalse(result);
    }

    @Test
    void shouldTriggerAlert_whenPriceMovesUpByAtLeastOnePercent() {

        StockResponse stock = createStock(
                new BigDecimal("1096.00"),
                new BigDecimal("1096.00")
        );

        boolean result = stockService.shouldTriggerAlert(
                stock,
                new BigDecimal("1106.96")
        );

        assertTrue(result);
    }

    @Test
    void shouldNotTriggerAlert_whenPriceDropsLessThanOnePercent() {

        StockResponse stock = createStock(
                new BigDecimal("1096.00"),
                new BigDecimal("1100.00")
        );

        boolean result = stockService.shouldTriggerAlert(
                stock,
                new BigDecimal("1090.00")
        );

        assertFalse(result);
    }

    @Test
    void shouldTriggerAlert_whenPriceDropsByAtLeastOnePercent() {

        StockResponse stock = createStock(
                new BigDecimal("1096.00"),
                new BigDecimal("1110.00")
        );

        boolean result = stockService.shouldTriggerAlert(
                stock,
                new BigDecimal("1099.00")
        );

        assertTrue(result);
    }
    @Test
    void shouldResetAlert_whenPriceFallsBelowTarget() {

        Stock stock = new Stock();
        stock.setId(1L);
        stock.setTicker("MU");
        stock.setTargetPrice(new BigDecimal("100.00"));
        stock.setLastAlertPrice(new BigDecimal("100.00"));
        stock.setAlertTriggered(true);

        when(stockRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(stock));

        boolean result = stockService.checkAndUpdateAlert(
                1L,
                new BigDecimal("99.00")
        );

        assertFalse(result);
        assertFalse(stock.getAlertTriggered());
        assertNull(stock.getLastAlertPrice());
    }
    @Test
    void shouldTriggerNewAlert_afterPriceFallsBelowTargetAndReachesTargetAgain() {

        Stock stock = new Stock();
        stock.setId(1L);
        stock.setTicker("MU");
        stock.setTargetPrice(new BigDecimal("100.00"));
        stock.setLastAlertPrice(new BigDecimal("100.00"));
        stock.setAlertTriggered(true);

        when(stockRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(stock));

        // Price falls below target → reset
        boolean firstResult = stockService.checkAndUpdateAlert(
                1L,
                new BigDecimal("99.00")
        );

        assertFalse(firstResult);
        assertFalse(stock.getAlertTriggered());
        assertNull(stock.getLastAlertPrice());

        // Price reaches target again → new alert
        boolean secondResult = stockService.checkAndUpdateAlert(
                1L,
                new BigDecimal("100.00")
        );

        assertTrue(secondResult);
        assertTrue(stock.getAlertTriggered());
        assertEquals(
                new BigDecimal("100.00"),
                stock.getLastAlertPrice()
        );
    }
    @Test
    void shouldCreateHolding_whenTickerDoesNotExist() {

        User user = mockPurchaseOwner();

        when(stockRepository.findByTickerIgnoreCaseAndUser_Id("NVDA", 1L))
                .thenReturn(Optional.empty());

        when(stockRepository.save(any(Stock.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        StockResponse response = stockService.createStock(
                purchase(3, "100", Currency.USD),
                user.getEmail()
        );

        assertEquals("NVDA", response.ticker());
        assertEquals(3, response.shares());
        assertEquals(new BigDecimal("100"), response.buyPrice());
        assertEquals(new BigDecimal("200"), response.targetPrice());
        verify(stockRepository).save(argThat(stock -> stock.getUser() == user));
    }

    @Test
    void shouldMergeExistingStockAndCalculateAveragePrice() {

        User user = mockPurchaseOwner();
        Stock existingStock = mockExistingHolding(user);

        when(stockRepository.save(existingStock))
                .thenReturn(existingStock);

        StockResponse response = stockService.createStock(
                purchase(3, "50", Currency.USD),
                user.getEmail()
        );

        assertEquals(1L, response.id());
        assertEquals(6, response.shares());
        assertEquals(new BigDecimal("75.0000"), response.buyPrice());
        assertEquals(new BigDecimal("150"), response.targetPrice());
        assertEquals("Original notes", response.notes());
        assertFalse(response.alertEnabled());
        assertTrue(response.alertTriggered());
        assertEquals(new BigDecimal("151"), response.lastAlertPrice());

        verify(stockRepository).save(existingStock);
    }

    @Test
    void shouldWeightAverageByShareCount() {

        User user = mockPurchaseOwner();
        Stock existingStock = mockExistingHolding(user);

        when(stockRepository.save(existingStock))
                .thenReturn(existingStock);

        StockResponse response = stockService.createStock(
                purchase(1, "50", Currency.USD),
                user.getEmail()
        );

        assertEquals(4, response.shares());
        assertEquals(new BigDecimal("87.5000"), response.buyPrice());
    }

    @Test
    void shouldRejectPurchaseWithDifferentCurrency() {

        User user = mockPurchaseOwner();
        Stock existingStock = mockExistingHolding(user);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> stockService.createStock(
                        purchase(3, "50", Currency.EUR),
                        user.getEmail()
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(3, existingStock.getShares());
        assertEquals(new BigDecimal("100"), existingStock.getBuyPrice());
        verify(stockRepository, never()).save(any(Stock.class));
    }

    @Test
    void shouldRejectPurchaseWhenShareCountWouldOverflow() {

        User user = mockPurchaseOwner();
        Stock existingStock = mockExistingHolding(user);
        existingStock.setShares(Integer.MAX_VALUE);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> stockService.createStock(
                        purchase(1, "50", Currency.USD),
                        user.getEmail()
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(Integer.MAX_VALUE, existingStock.getShares());
        verify(stockRepository, never()).save(any(Stock.class));
    }

    private User mockPurchaseOwner() {

        User user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");

        when(userRepository.findForUpdateByEmail(user.getEmail()))
                .thenReturn(Optional.of(user));

        return user;
    }

    private Stock mockExistingHolding(User user) {

        Stock stock = new Stock();
        stock.setId(1L);
        stock.setTicker("NVDA");
        stock.setCompanyName("NVIDIA");
        stock.setUser(user);
        stock.setShares(3);
        stock.setBuyPrice(new BigDecimal("100"));
        stock.setCurrency(Currency.USD);
        stock.setTargetPrice(new BigDecimal("150"));
        stock.setNotes("Original notes");
        stock.setAlertEnabled(false);
        stock.setAlertTriggered(true);
        stock.setLastAlertPrice(new BigDecimal("151"));

        when(stockRepository.findByTickerIgnoreCaseAndUser_Id("NVDA", user.getId()))
                .thenReturn(Optional.of(stock));

        return stock;
    }

    private CreateStockRequest purchase(
            int shares,
            String price,
            Currency currency) {

        return new CreateStockRequest(
                " nvda ",
                "NVIDIA",
                shares,
                new BigDecimal(price),
                currency,
                new BigDecimal("200"),
                "New purchase notes",
                true
        );
    }

    private StockResponse createStock(
            BigDecimal targetPrice,
            BigDecimal lastAlertPrice) {

        return new StockResponse(
                1L,
                "MU",
                "Micron Technology, Inc.",
                5,
                new BigDecimal("1015.60"),
                Currency.USD,
                targetPrice,
                "Testing alert",
                true,
                false,
                lastAlertPrice,
                null,
                null
        );
    }

}