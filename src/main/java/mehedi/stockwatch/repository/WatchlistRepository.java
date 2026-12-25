package mehedi.stockwatch.repository;

import jakarta.persistence.LockModeType;
import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.entity.WatchlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface WatchlistRepository extends JpaRepository<WatchlistItem, Long> {

    List<WatchlistItem> findAllByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    Optional<WatchlistItem> findByIdAndUserId(Long id, Long userId);

    Optional<WatchlistItem> findByUserIdAndTickerAndCurrencyAndTargetPrice(
            Long userId, String ticker, Currency currency, BigDecimal targetPrice
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WatchlistItem> findForUpdateByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WatchlistItem> findForUpdateById(Long id);
}
