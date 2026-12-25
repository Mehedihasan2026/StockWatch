package mehedi.stockwatch.repository;

import mehedi.stockwatch.entity.StockPurchase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockPurchaseRepository extends JpaRepository<StockPurchase, Long> {

    List<StockPurchase> findAllByUserIdOrderByRecordedAtDescIdDesc(Long userId);
}
