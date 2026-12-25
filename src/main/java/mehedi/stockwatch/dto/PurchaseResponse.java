package mehedi.stockwatch.dto;

import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.entity.PurchaseEntryType;
import mehedi.stockwatch.entity.StockPurchase;

import java.math.BigDecimal;
import java.time.Instant;

public record PurchaseResponse(
        Long id,
        Long stockId,
        String ticker,
        String companyName,
        int shares,
        BigDecimal unitPrice,
        BigDecimal totalCost,
        Currency currency,
        PurchaseEntryType entryType,
        Instant recordedAt
) {
    public static PurchaseResponse from(StockPurchase purchase) {
        return new PurchaseResponse(
                purchase.getId(), purchase.getStockId(), purchase.getTicker(),
                purchase.getCompanyName(), purchase.getShares(), purchase.getUnitPrice(),
                purchase.getTotalCost(), purchase.getCurrency(), purchase.getEntryType(),
                purchase.getRecordedAt()
        );
    }
}
