package mehedi.stockwatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "watchlist_items")
@Getter
@Setter
public class WatchlistItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 20)
    private String ticker;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "target_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal targetPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Currency currency;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "alert_enabled", nullable = false)
    private boolean alertEnabled = true;

    @Column(name = "alert_triggered", nullable = false)
    private boolean alertTriggered;

    @Column(name = "last_price", precision = 22, scale = 8)
    private BigDecimal lastPrice;

    @Column(name = "quote_currency", length = 12)
    private String quoteCurrency;

    @Column(name = "quote_updated_at")
    private Instant quoteUpdatedAt;

    @Column(name = "last_triggered_at")
    private Instant lastTriggeredAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
