package com.yash.banking_transaction_service.service.outbox;

import com.yash.banking_transaction_service.entity.OutboxEvent;
import com.yash.banking_transaction_service.enums.OutboxStatus;
import com.yash.banking_transaction_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxClaimServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @InjectMocks
    private OutboxClaimService outboxClaimService;

    private String workerId;

    @BeforeEach
    void setUp() {
        workerId = "worker-123";
    }

    @Test
    void claimNextEvent_ShouldClaimAndReturnEvent_WhenPendingEventExists() {

        OutboxEvent event = mock(OutboxEvent.class);

        when(outboxEventRepository.findNextPendingForUpdate(
                OutboxStatus.PENDING.name()
        )).thenReturn(Optional.of(event));

        OutboxEvent result = outboxClaimService.claimNextEvent(workerId);

        assertNotNull(result);
        assertSame(event, result);

        verify(outboxEventRepository)
                .findNextPendingForUpdate(OutboxStatus.PENDING.name());

        verify(event).markProcessing(workerId);
    }

    @Test
    void claimNextEvent_ShouldReturnNull_WhenNoPendingEventExists() {

        when(outboxEventRepository.findNextPendingForUpdate(
                OutboxStatus.PENDING.name()
        )).thenReturn(Optional.empty());

        OutboxEvent result = outboxClaimService.claimNextEvent(workerId);

        assertNull(result);

        verify(outboxEventRepository)
                .findNextPendingForUpdate(OutboxStatus.PENDING.name());
    }

    @Test
    void claimNextEvent_ShouldPropagateException_WhenEventCannotBeClaimed() {

        OutboxEvent event = mock(OutboxEvent.class);

        when(outboxEventRepository.findNextPendingForUpdate(
                OutboxStatus.PENDING.name()
        )).thenReturn(Optional.of(event));

        IllegalStateException exception = new IllegalStateException(
                "Event is not in PENDING state"
        );

        doThrow(exception).when(event).markProcessing(workerId);

        IllegalStateException result = assertThrows(
                IllegalStateException.class,
                () -> outboxClaimService.claimNextEvent(workerId)
        );

        assertSame(exception, result);

        verify(event).markProcessing(workerId);
    }

}