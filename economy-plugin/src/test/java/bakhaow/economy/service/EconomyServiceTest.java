package bakhaow.economy.service;

import bakhaow.vault.api.StorageProvider;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;

public class EconomyServiceTest {

    @Test
    void testBalanceCreation() {
        StorageProvider mockStorage = Mockito.mock(StorageProvider.class);
        Mockito.when(mockStorage.load("accounts", "TestPlayer"))
                .thenReturn(CompletableFuture.completedFuture(null));

        EconomyService service = new EconomyService(mockStorage);
        double bal = service.getBalanceAsync("TestPlayer").join();
        assertEquals(1000.0, bal, 0.0001);
    }

    @Test
    void testTransferSuccess() {
        EconomyService service = new EconomyService();
        service.setBalance("Player1", 5000);
        service.setBalance("Player2", 1000);

        boolean ok = service.transferAsync("Player1", "Player2", 100).join();
        assertTrue(ok);
        assertEquals(4900.0, service.getBalance("Player1"), 0.0001);
        assertEquals(1100.0, service.getBalance("Player2"), 0.0001);
    }

    @Test
    void testTransferInsufficientFunds() {
        EconomyService service = new EconomyService();
        service.setBalance("Player1", 50);
        boolean ok = service.transferAsync("Player1", "Player2", 100).join();
        assertFalse(ok);
    }
}

