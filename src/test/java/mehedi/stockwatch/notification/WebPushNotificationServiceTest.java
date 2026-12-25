package mehedi.stockwatch.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interaso.webpush.WebPushService;
import mehedi.stockwatch.dto.StockResponse;
import mehedi.stockwatch.entity.Currency;
import mehedi.stockwatch.repository.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

class WebPushNotificationServiceTest {

    private PushSubscriptionRepository repository;

    private StockRepository stockRepository;

    private WebPushService webPushService;

    private WebPushNotificationService service;


    @BeforeEach
    void setUp() {

        repository =
                mock(
                        PushSubscriptionRepository.class
                );

        stockRepository =
                mock(
                        StockRepository.class
                );

        webPushService =
                mock(
                        WebPushService.class
                );


        service =
                new WebPushNotificationService(
                        repository,
                        stockRepository,
                        webPushService,
                        new ObjectMapper()
                );
    }


    @Test
    void shouldNotSendNotificationWhenStockHasNoOwner() {

        StockResponse stock =
                createStock();


        when(
                stockRepository
                        .findOwnerUserIdByStockId(
                                stock.id()
                        )
        ).thenReturn(
                Optional.empty()
        );


        service.sendStockAlert(
                stock,
                new BigDecimal(
                        "105.00"
                )
        );


        verifyNoInteractions(
                repository
        );

        verifyNoInteractions(
                webPushService
        );
    }


    @Test
    void shouldNotSendWhenOwnerHasNoSubscriptions() {

        StockResponse stock =
                createStock();

        Long ownerId =
                42L;


        when(
                stockRepository
                        .findOwnerUserIdByStockId(
                                stock.id()
                        )
        ).thenReturn(
                Optional.of(
                        ownerId
                )
        );


        when(
                repository
                        .findAllByUser_Id(
                                ownerId
                        )
        ).thenReturn(
                List.of()
        );


        service.sendStockAlert(
                stock,
                new BigDecimal(
                        "105.00"
                )
        );


        verify(repository)
                .findAllByUser_Id(
                        ownerId
                );


        verifyNoInteractions(
                webPushService
        );
    }


    @Test
    void shouldQueryOnlyStockOwnersSubscriptions() {

        StockResponse stock =
                createStock();

        Long ownerId =
                42L;


        when(
                stockRepository
                        .findOwnerUserIdByStockId(
                                stock.id()
                        )
        ).thenReturn(
                Optional.of(
                        ownerId
                )
        );


        when(
                repository
                        .findAllByUser_Id(
                                ownerId
                        )
        ).thenReturn(
                List.of()
        );


        service.sendStockAlert(
                stock,
                new BigDecimal(
                        "105.00"
                )
        );


        verify(
                stockRepository
        ).findOwnerUserIdByStockId(
                stock.id()
        );


        verify(
                repository
        ).findAllByUser_Id(
                ownerId
        );


        verify(
                repository,
                never()
        ).findAll();
    }


    @Test
    void shouldSendBuyAlertOnlyToWatchlistOwner() {
        when(repository.findAllByUser_Id(42L)).thenReturn(List.of());

        service.sendWatchlistAlert(new WatchlistAlert(
                42L, "NVDA", Currency.USD, new BigDecimal("150"), new BigDecimal("145")));

        verify(repository).findAllByUser_Id(42L);
        verifyNoInteractions(stockRepository, webPushService);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldSendBelowTargetPayloadToSubscribedDevice() throws Exception {
        PushSubscription subscription = new PushSubscription();
        subscription.setEndpoint("https://example.test/push");
        subscription.setP256dh("public-key");
        subscription.setAuth("auth");
        when(repository.findAllByUser_Id(42L)).thenReturn(List.of(subscription));

        service.sendWatchlistAlert(new WatchlistAlert(
                42L, "NVDA", Currency.USD, new BigDecimal("150"), new BigDecimal("145")));

        verify(webPushService).send(
                argThat(payload -> payload.contains("buy target reached") && payload.contains("at or below buy target 150")),
                eq(subscription.getEndpoint()), eq(subscription.getP256dh()), eq(subscription.getAuth()),
                isNull(), isNull(), isNull());
    }

    private StockResponse createStock() {

        LocalDateTime now =
                LocalDateTime.now();


        return new StockResponse(
                1L,
                "MU",
                "Micron Technology",
                5,
                new BigDecimal(
                        "100.00"
                ),
                Currency.USD,
                new BigDecimal(
                        "103.00"
                ),
                "Test stock",
                true,
                false,
                null,
                now,
                now,
                new BigDecimal("500.00")
        );
    }
}
