package mehedi.stockwatch.controller;

import mehedi.stockwatch.dto.PurchaseResponse;
import mehedi.stockwatch.service.StockService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {

    private final StockService stockService;

    public PurchaseController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    public List<PurchaseResponse> getPurchases(Authentication authentication) {
        return stockService.getPurchaseHistory(authentication.getName());
    }
}
