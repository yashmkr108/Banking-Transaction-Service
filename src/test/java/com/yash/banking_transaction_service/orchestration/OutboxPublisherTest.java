
package com.yash.banking_transaction_service.orchestration;

import com.yash.banking_transaction_service.entity.OutboxEvent;
import com.yash.banking_transaction_service.service.EmailService;
import com.yash.banking_transaction_service.service.outbox.OutboxClaimService;
import com.yash.banking_transaction_service.service.outbox.OutboxCompletionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxClaimService outboxClaimService;

    @Mock
    private OutboxCompletionService outboxCompletionService;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private OutboxPublisher outboxPublisher;

    @Test
    @DisplayName("Should publish event successfully")
    void shouldPublishEventSuccessfully() {
        String workerId = "worker-1";
        OutboxEvent event = mock(OutboxEvent.class);
        Long eventId = 1L;

        when(outboxClaimService.claimNextEvent(workerId))
                .thenReturn(event);

        when(event.getId()).thenReturn(eventId);

        boolean result = outboxPublisher.publishNext(workerId);

        assertTrue(result);

        verify(outboxClaimService).claimNextEvent(workerId);
        verify(emailService).sendTransferCompletedEmail(event);
        verify(outboxCompletionService).markCompleted(eventId);
    }

    @Test
    @DisplayName("Should return false when no event is available")
    void shouldReturnFalseWhenNoEventIsAvailable() {
        String workerId = "worker-1";

        when(outboxClaimService.claimNextEvent(workerId))
                .thenReturn(null);

        boolean result = outboxPublisher.publishNext(workerId);

        assertFalse(result);

        verify(outboxClaimService).claimNextEvent(workerId);
        verifyNoInteractions(emailService, outboxCompletionService);
    }

    @Test
    @DisplayName("Should propagate exception when email sending fails")
    void shouldPropagateExceptionWhenEmailSendingFails() {
        String workerId = "worker-1";
        OutboxEvent event = mock(OutboxEvent.class);

        RuntimeException exception =
                new RuntimeException("Email delivery failed");

        when(outboxClaimService.claimNextEvent(workerId))
                .thenReturn(event);

        doThrow(exception)
                .when(emailService)
                .sendTransferCompletedEmail(event);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> outboxPublisher.publishNext(workerId)
        );

        assertSame(exception, thrown);

        verify(emailService).sendTransferCompletedEmail(event);
        verifyNoInteractions(outboxCompletionService);
    }

    @Test
    @DisplayName("Should propagate exception when event completion fails")
    void shouldPropagateExceptionWhenEventCompletionFails() {
        String workerId = "worker-1";
        OutboxEvent event = mock(OutboxEvent.class);
        Long eventId = 1L;

        RuntimeException exception =
                new RuntimeException("Event completion failed");

        when(outboxClaimService.claimNextEvent(workerId))
                .thenReturn(event);

        when(event.getId()).thenReturn(eventId);

        doThrow(exception)
                .when(outboxCompletionService)
                .markCompleted(eventId);

        RuntimeException thrown = assertThrows(
                RuntimeException.class,
                () -> outboxPublisher.publishNext(workerId)
        );

        assertSame(exception, thrown);

        verify(emailService).sendTransferCompletedEmail(event);
        verify(outboxCompletionService).markCompleted(eventId);
    }
}
