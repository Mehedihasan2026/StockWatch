package mehedi.stockwatch.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "stock_purchase_history")
@Getter
public class StockPurchase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "stock_id")
    private Long stockId;

    @Column(nullable = false, length = 20)
    private String ticker;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(nullable = false)
    private Integer shares;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "total_cost", nullable = false, precision = 22, scale = 4)
    private BigDecimal totalCost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Currency currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private PurchaseEntryType entryType;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected StockPurchase() {
    }

    public StockPurchase(Stock stock, int shares, BigDecimal unitPrice,
                         BigDecimal totalCost, PurchaseEntryType entryType) {
        this.userId = stock.getUser().getId();
        this.stockId = stock.getId();
        this.ticker = stock.getTicker();
        this.companyName = stock.getCompanyName();
        this.shares = shares;
        this.unitPrice = unitPrice;
        this.totalCost = totalCost;
        this.currency = stock.getCurrency();
        this.entryType = entryType;
        this.recordedAt = Instant.now();
    }
}
