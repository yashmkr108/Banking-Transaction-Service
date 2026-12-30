package com.yash.banking_transaction_service.service.outbox;

import com.yash.banking_transaction_service.config.OutboxRetryProperties;
import com.yash.banking_transaction_service.enums.OutboxStatus;
import com.yash.banking_transaction_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxRecoveryServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private OutboxRetryProperties retryProperties;

    @InjectMocks
    private OutboxRecoveryService outboxRecoveryService;

    private Instant cutoff;
    private int maxAttempts;

    @BeforeEach
    void setUp() {
        cutoff = Instant.parse("2026-12-30T10:00:00Z");
        maxAttempts = 5;
    }

    @Test
    void recoverStaleEvents_ShouldReturnRecoveredCount() {

        when(retryProperties.maxAttempts()).thenReturn(maxAttempts);

        when(outboxEventRepository.recoverStaleEvents(
                OutboxStatus.PROCESSING,
                OutboxStatus.PENDING,
                OutboxStatus.FAILED,
                maxAttempts,
                cutoff
        )).thenReturn(3);

        int result = outboxRecoveryService.recoverStaleEvents(cutoff);

        assertEquals(3, result);

        verify(retryProperties).maxAttempts();

        verify(outboxEventRepository).recoverStaleEvents(
                OutboxStatus.PROCESSING,
                OutboxStatus.PENDING,
                OutboxStatus.FAILED,
                maxAttempts,
                cutoff
        );
    }

    @Test
    void recoverStaleEvents_ShouldReturnZero_WhenNoEventsAreRecovered() {

        when(retryProperties.maxAttempts()).thenReturn(maxAttempts);

        when(outboxEventRepository.recoverStaleEvents(
                OutboxStatus.PROCESSING,
                OutboxStatus.PENDING,
                OutboxStatus.FAILED,
                maxAttempts,
                cutoff
        )).thenReturn(0);

        int result = outboxRecoveryService.recoverStaleEvents(cutoff);

        assertEquals(0, result);

        verify(retryProperties).maxAttempts();

        verify(outboxEventRepository).recoverStaleEvents(
                OutboxStatus.PROCESSING,
                OutboxStatus.PENDING,
                OutboxStatus.FAILED,
                maxAttempts,
                cutoff
        );
    }

    @Test
    void recoverStaleEvents_ShouldPropagateException_WhenRepositoryFails() {

        when(retryProperties.maxAttempts()).thenReturn(maxAttempts);

        RuntimeException expectedException =
                new RuntimeException("Database operation failed");

        when(outboxEventRepository.recoverStaleEvents(
                OutboxStatus.PROCESSING,
                OutboxStatus.PENDING,
                OutboxStatus.FAILED,
                maxAttempts,
                cutoff
        )).thenThrow(expectedException);

        RuntimeException actualException = org.junit.jupiter.api.Assertions
                .assertThrows(
                        RuntimeException.class,
                        () -> outboxRecoveryService.recoverStaleEvents(cutoff)
                );

        assertEquals(expectedException, actualException);

        verify(retryProperties).maxAttempts();
    }
}