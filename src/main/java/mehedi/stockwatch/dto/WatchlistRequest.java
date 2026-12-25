package mehedi.stockwatch.dto;

import jakarta.validation.constraints.*;
import mehedi.stockwatch.entity.Currency;

import java.math.BigDecimal;

public record WatchlistRequest(
        @NotBlank @Size(max = 20) String ticker,
        @NotBlank @Size(max = 255) String companyName,
        @NotNull @DecimalMin("0.0001") @Digits(integer = 8, fraction = 4)
        BigDecimal targetPrice,
        @NotNull Currency currency,
        @Size(max = 2000) String notes,
        @NotNull Boolean alertEnabled
) {
}
