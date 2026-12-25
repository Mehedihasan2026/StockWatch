package mehedi.stockwatch.service;

import mehedi.stockwatch.dto.CreateStockRequest;
import mehedi.stockwatch.dto.CurrentPriceResponse;
import mehedi.stockwatch.dto.StockResponse;
import mehedi.stockwatch.dto.PurchaseResponse;
import mehedi.stockwatch.dto.UpdateStockRequest;
import mehedi.stockwatch.entity.Stock;
import mehedi.stockwatch.entity.StockPurchase;
import mehedi.stockwatch.entity.PurchaseEntryType;
import mehedi.stockwatch.entity.User;
import mehedi.stockwatch.exception.StockAlreadyExistsException;
import mehedi.stockwatch.exception.StockNotFoundException;
import mehedi.stockwatch.market.MarketDataService;
import mehedi.stockwatch.repository.StockRepository;
import mehedi.stockwatch.repository.StockPurchaseRepository;
import mehedi.stockwatch.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;


@Service
public class StockService {

    private final StockRepository stockRepository;
    private final MarketDataService marketDataService;
    private final UserRepository userRepository;
    private final StockPurchaseRepository purchaseRepository;

    public StockService(
            StockRepository stockRepository,
            MarketDataService marketDataService,
            UserRepository userRepository,
            StockPurchaseRepository purchaseRepository) {

        this.stockRepository = stockRepository;
        this.marketDataService = marketDataService;
        this.userRepository = userRepository;
        this.purchaseRepository = purchaseRepository;
    }

    @Transactional
    public StockResponse createStock(
            CreateStockRequest request,
            String userEmail) {

        User user =
                getUserForUpdate(userEmail);

        String ticker =
                normalizeTicker(
                        request.ticker()
                );
        Optional<Stock> existingStock =
                stockRepository
                        .findByTickerIgnoreCaseAndUser_Id(
                                ticker,
                                user.getId()
                        );

        if (existingStock.isPresent()) {

            return mergeStock(
                    existingStock.get(),
                    request
            );
        }

        Stock stock =
                new Stock();

        stock.setTicker(ticker);

        stock.setCompanyName(
                request.companyName()
        );

        stock.setShares(
                request.shares()
        );

        stock.setBuyPrice(
                request.buyPrice()
        );

        stock.setTotalCost(purchaseCost(request.shares(), request.buyPrice()));

        stock.setCurrency(
                request.currency()
        );

        stock.setTargetPrice(
                request.targetPrice()
        );

        stock.setNotes(
                request.notes()
        );

        stock.setAlertEnabled(
                request.alertEnabled() != null
                        ? request.alertEnabled()
                        : true
        );

        stock.setAlertTriggered(false);

        stock.setLastAlertPrice(null);

        stock.setUser(user);

        LocalDateTime now =
                LocalDateTime.now();

        stock.setCreatedAt(now);
        stock.setUpdatedAt(now);

        Stock saved = stockRepository.save(stock);
        recordPurchase(saved, request.shares(), request.buyPrice(),
                saved.getTotalCost(), PurchaseEntryType.BUY);
        return toResponse(saved);
    }


    public List<StockResponse> getAllStocks(
            String userEmail) {

        User user =
                getUser(userEmail);

        return stockRepository
                .findAllByUser_IdOrderByCreatedAtDesc(
                        user.getId()
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }


    public StockResponse getStockById(
            Long id,
            String userEmail) {

        User user =
                getUser(userEmail);

        Stock stock =
                findOwnedStock(
                        id,
                        user.getId()
                );

        return toResponse(stock);
    }


    @Transactional
    public StockResponse updateStock(
            Long id,
            UpdateStockRequest request,
            String userEmail) {

        User user =
                getUserForUpdate(userEmail);

        Stock stock =
                findOwnedStockForUpdate(
                        id,
                        user.getId()
                );

        String ticker =
                normalizeTicker(
                        request.ticker()
                );

        boolean duplicateTicker =
                stockRepository
                        .existsByTickerIgnoreCaseAndUser_IdAndIdNot(
                                ticker,
                                user.getId(),
                                id
                        );

        if (duplicateTicker) {

            throw new StockAlreadyExistsException(
                    "You already monitor "
                            + ticker
                            + "."
            );
        }

        boolean targetPriceChanged =
                stock.getTargetPrice()
                        .compareTo(
                                request.targetPrice()
                        ) != 0;

        boolean holdingChanged = !stock.getTicker().equals(ticker)
                || !stock.getShares().equals(request.shares())
                || stock.getBuyPrice().compareTo(request.buyPrice()) != 0
                || stock.getCurrency() != request.currency();

        stock.setTicker(ticker);

        stock.setCompanyName(
                request.companyName()
        );

        stock.setShares(
                request.shares()
        );

        stock.setBuyPrice(
                request.buyPrice()
        );

        stock.setCurrency(
                request.currency()
        );
        if (holdingChanged) {
            stock.setTotalCost(purchaseCost(request.shares(), request.buyPrice()));
        }

        stock.setTargetPrice(
                request.targetPrice()
        );

        stock.setNotes(
                request.notes()
        );

        stock.setAlertEnabled(
                request.alertEnabled() != null
                        ? request.alertEnabled()
                        : stock.getAlertEnabled()
        );

        /*
         * A changed target starts a new alert cycle.
         */
        if (targetPriceChanged) {

            stock.setAlertTriggered(false);
            stock.setLastAlertPrice(null);
        }

        stock.setUpdatedAt(
                LocalDateTime.now()
        );

        Stock saved = stockRepository.save(stock);
        if (holdingChanged) {
            recordPurchase(saved, saved.getShares(), saved.getBuyPrice(),
                    saved.getTotalCost(), PurchaseEntryType.ADJUSTMENT);
        }
        return toResponse(saved);
    }


    @Transactional
    public void deleteStock(
            Long id,
            String userEmail) {

        User user =
                getUserForUpdate(userEmail);

        Stock stock =
                findOwnedStockForUpdate(
                        id,
                        user.getId()
                );

        stockRepository.delete(stock);
    }


    public CurrentPriceResponse getCurrentPrice(
            Long id,
            String userEmail) {

        User user =
                getUser(userEmail);

        Stock stock =
                findOwnedStock(
                        id,
                        user.getId()
                );

        BigDecimal currentPrice =
                marketDataService
                        .getCurrentPrice(
                                stock.getTicker()
                        );

        return new CurrentPriceResponse(
                stock.getTicker(),
                currentPrice,
                stock.getCurrency()
        );
    }


    /*
     * Background scheduler method.
     *
     * This intentionally returns alert-enabled
     * stocks across all users.
     */
    public List<StockResponse>
    getStocksForMonitoring() {

        return stockRepository
                .findByAlertEnabledTrue()
                .stream()
                .map(this::toResponse)
                .toList();
    }


    public boolean shouldTriggerAlert(
            StockResponse stock,
            BigDecimal currentPrice) {

        if (
                currentPrice.compareTo(
                        stock.targetPrice()
                ) < 0
        ) {
            return false;
        }

        if (
                stock.lastAlertPrice()
                        == null
        ) {
            return true;
        }

        BigDecimal threshold =
                stock.targetPrice()
                        .multiply(
                                BigDecimal
                                        .valueOf(0.01)
                        );

        BigDecimal priceMovement =
                currentPrice
                        .subtract(
                                stock.lastAlertPrice()
                        )
                        .abs();

        return priceMovement
                .compareTo(threshold)
                >= 0;
    }


    @Transactional
    public boolean checkAndUpdateAlert(
            Long stockId,
            BigDecimal currentPrice) {

        Stock stock =
                stockRepository
                        .findForUpdateById(stockId)
                        .orElseThrow(() ->
                                new StockNotFoundException(
                                        "Stock not found with id: "
                                                + stockId
                                )
                        );

        if (
                currentPrice.compareTo(
                        stock.getTargetPrice()
                ) < 0
        ) {

            if (
                    stock.getLastAlertPrice()
                            != null
                            ||
                            Boolean.TRUE.equals(
                                    stock.getAlertTriggered()
                            )
            ) {

                stock.setLastAlertPrice(
                        null
                );

                stock.setAlertTriggered(
                        false
                );

                stockRepository.save(
                        stock
                );
            }

            return false;
        }

        StockResponse stockResponse =
                toResponse(stock);

        if (
                !shouldTriggerAlert(
                        stockResponse,
                        currentPrice
                )
        ) {
            return false;
        }

        stock.setLastAlertPrice(
                currentPrice
        );

        stock.setAlertTriggered(
                true
        );

        stockRepository.save(stock);

        return true;
    }


    private Stock findOwnedStock(
            Long stockId,
            Long userId) {

        return stockRepository
                .findByIdAndUser_Id(
                        stockId,
                        userId
                )
                .orElseThrow(() ->
                        new StockNotFoundException(
                                "Stock not found: "
                                        + stockId
                        )
                );
    }


    private Stock findOwnedStockForUpdate(
            Long stockId,
            Long userId) {

        return stockRepository
                .findForUpdateByIdAndUser_Id(
                        stockId,
                        userId
                )
                .orElseThrow(() ->
                        new StockNotFoundException(
                                "Stock not found: " + stockId
                        )
                );
    }


    /*
     * Take the user lock before any stock locks. This also serializes
     * the first purchase of a ticker, when no stock row exists yet.
     */
    private User getUserForUpdate(String email) {

        // Authentication supplies the user's stored email.
        return userRepository
                .findForUpdateByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Authenticated user not found."
                        )
                );
    }


    private User getUser(
            String email) {

        return userRepository
                .findByEmailIgnoreCase(
                        email
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Authenticated user not found."
                        )
                );
    }


    private String normalizeTicker(
            String ticker) {

        return ticker
                .trim()
                .toUpperCase(
                        Locale.ROOT
                );
    }


    private StockResponse toResponse(
            Stock stock) {

        return new StockResponse(
                stock.getId(),
                stock.getTicker(),
                stock.getCompanyName(),
                stock.getShares(),
                stock.getBuyPrice(),
                stock.getCurrency(),
                stock.getTargetPrice(),
                stock.getNotes(),
                stock.getAlertEnabled(),
                stock.getAlertTriggered(),
                stock.getLastAlertPrice(),
                stock.getCreatedAt(),
                stock.getUpdatedAt(),
                stock.getTotalCost()
        );
    }
    private BigDecimal purchaseCost(int shares, BigDecimal unitPrice) {
        return unitPrice.multiply(BigDecimal.valueOf(shares));
    }

    private void recordPurchase(Stock stock, int shares, BigDecimal unitPrice,
                                BigDecimal cost, PurchaseEntryType type) {
        purchaseRepository.save(new StockPurchase(stock, shares, unitPrice, cost, type));
    }

    @Transactional(readOnly = true)
    public List<PurchaseResponse> getPurchaseHistory(String userEmail) {
        User user = getUser(userEmail);
        return purchaseRepository.findAllByUserIdOrderByRecordedAtDescIdDesc(user.getId())
                .stream().map(PurchaseResponse::from).toList();
    }

    private StockResponse mergeStock(
            Stock existingStock,
            CreateStockRequest request) {

        if (existingStock.getCurrency() != request.currency()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Purchase currency must match existing stock currency."
            );
        }

        long totalShares =
                (long) existingStock.getShares() + request.shares();

        if (totalShares > Integer.MAX_VALUE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Total shares exceed the supported limit."
            );
        }

        BigDecimal newCost = purchaseCost(request.shares(), request.buyPrice());
        BigDecimal totalCost = existingStock.getTotalCost().add(newCost);
        BigDecimal averagePrice = totalCost.divide(
                BigDecimal.valueOf(totalShares), 4, RoundingMode.HALF_UP
        );

        existingStock.setShares((int) totalShares);

        existingStock.setBuyPrice(averagePrice);
        existingStock.setTotalCost(totalCost);

        existingStock.setUpdatedAt(LocalDateTime.now());

        Stock saved = stockRepository.save(existingStock);
        recordPurchase(saved, request.shares(), request.buyPrice(),
                newCost, PurchaseEntryType.BUY);
        return toResponse(saved);
    }
}
