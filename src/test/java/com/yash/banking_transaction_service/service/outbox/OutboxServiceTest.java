package com.yash.banking_transaction_service.service.outbox;

import com.yash.banking_transaction_service.entity.OutboxEvent;
import com.yash.banking_transaction_service.enums.OutboxEventType;
import com.yash.banking_transaction_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxServiceTest {

    @Mock
    private OutboxEventRepository repository;

    @InjectMocks
    private OutboxService outboxService;

    private OutboxEventType eventType;
    private String aggregateType;
    private String aggregateId;
    private String payload;

    @BeforeEach
    void setUp() {
        eventType = OutboxEventType.TRANSFER_COMPLETED;
        aggregateType = "TRANSFER";
        aggregateId = "TRF-123";
        payload = "{\"transferReference\":\"TRF-123\"}";
    }

    @Test
    void create_ShouldSaveAndReturnEvent() {

        ArgumentCaptor<OutboxEvent> captor =
                ArgumentCaptor.forClass(OutboxEvent.class);

        when(repository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent result = outboxService.create(
                eventType,
                aggregateType,
                aggregateId,
                payload
        );

        verify(repository).save(captor.capture());

        OutboxEvent savedEvent = captor.getValue();

        assertNotNull(result);
        assertSame(savedEvent, result);

        assertEquals(eventType, savedEvent.getEventType());
        assertEquals(aggregateType, savedEvent.getAggregateType());
        assertEquals(aggregateId, savedEvent.getAggregateId());
        assertEquals(payload, savedEvent.getPayload());
    }

    @Test
    void create_ShouldPropagateException_WhenRepositorySaveFails() {

        RuntimeException expectedException =
                new RuntimeException("Database save failed");

        when(repository.save(any(OutboxEvent.class)))
                .thenThrow(expectedException);

        RuntimeException actualException = assertThrows(
                RuntimeException.class,
                () -> outboxService.create(
                        eventType,
                        aggregateType,
                        aggregateId,
                        payload
                )
        );

        assertSame(expectedException, actualException);

        verify(repository).save(any(OutboxEvent.class));
    }
}