package com.yash.banking_transaction_service.service.outbox;

import com.yash.banking_transaction_service.entity.OutboxEvent;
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
class OutboxCompletionServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @InjectMocks
    private OutboxCompletionService outboxCompletionService;

    private Long eventId;

    @BeforeEach
    void setUp() {
        eventId = 1L;
    }

    @Test
    void markCompleted_ShouldMarkEventCompleted_WhenEventExists() {

        OutboxEvent event = mock(OutboxEvent.class);

        when(outboxEventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        outboxCompletionService.markCompleted(eventId);

        verify(outboxEventRepository).findById(eventId);
        verify(event).markCompleted();
    }

    @Test
    void markCompleted_ShouldThrowException_WhenEventDoesNotExist() {

        when(outboxEventRepository.findById(eventId))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> outboxCompletionService.markCompleted(eventId)
        );

        assertEquals(
                "Outbox event not found: " + eventId,
                exception.getMessage()
        );

        verify(outboxEventRepository).findById(eventId);
        verifyNoMoreInteractions(outboxEventRepository);
    }

    @Test
    void markCompleted_ShouldPropagateException_WhenEventCannotBeCompleted() {

        OutboxEvent event = mock(OutboxEvent.class);

        when(outboxEventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        IllegalStateException expectedException =
                new IllegalStateException("Event is not PROCESSING");

        doThrow(expectedException).when(event).markCompleted();

        IllegalStateException actualException = assertThrows(
                IllegalStateException.class,
                () -> outboxCompletionService.markCompleted(eventId)
        );

        assertSame(expectedException, actualException);

        verify(outboxEventRepository).findById(eventId);
        verify(event).markCompleted();
    }
}