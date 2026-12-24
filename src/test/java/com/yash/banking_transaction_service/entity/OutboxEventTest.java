package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.OutboxEventType;
import com.yash.banking_transaction_service.enums.OutboxStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

public class OutboxEventTest {

    private OutboxEvent event;

    private OutboxEvent createEventInState(OutboxStatus status) {

        OutboxEvent event = new OutboxEvent(
                OutboxEventType.TRANSFER_COMPLETED,
                "TRANSFER",
                "TR-101",
                "Transfer completed"
        );

        if (status == OutboxStatus.PROCESSING) {
            event.markProcessing("worker-1");
        }

        if (status == OutboxStatus.COMPLETED) {
            event.markProcessing("worker-1");
            event.markCompleted();
        }

        return event;
    }

    @BeforeEach
    void setup() {
        event = new OutboxEvent(
                OutboxEventType.TRANSFER_COMPLETED,
                "TRANSFER",
                "TR-101",
                "Transfer completed"
        );
    }

    // Constructor
    @Test
    @DisplayName("Should construct an outbox event")
    void shouldConstructAnOutboxEvent() {
        assertEquals(OutboxEventType.TRANSFER_COMPLETED, event.getEventType());
        assertEquals("TRANSFER", event.getAggregateType());
        assertEquals("TR-101", event.getAggregateId());
        assertEquals("Transfer completed", event.getPayload());
        assertEquals(0, event.getAttempts());
        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertNotNull(event.getCreatedAt());
    }

    // Mark processing
    @Test
    @DisplayName("Should mark processing")
    void shouldMarkProcessing() {
        event.markProcessing("w-101");

        assertEquals(OutboxStatus.PROCESSING, event.getStatus());
        assertEquals(1, event.getAttempts());
        assertEquals("w-101", event.getLockedBy());
        assertNotNull(event.getLockedAt());
    }

    @ParameterizedTest
    @DisplayName("Should throw exception when event is not pending")
    @EnumSource(
            value = OutboxStatus.class,
            names = {"PROCESSING", "COMPLETED"}
    )
    void shouldThrowExceptionWhenEventIsNotPending(OutboxStatus status) {
        OutboxEvent invalidEvent = createEventInState(status);

        assertThrows(
                IllegalStateException.class,
                () -> invalidEvent.markProcessing("worker-2")
        );

        assertEquals(status, invalidEvent.getStatus());
    }

    // Mark Completed
    @Test
    @DisplayName("Should mark completed")
    void shouldMarkCompleted() {
        event.markProcessing("w-101");

        event.markCompleted();

        assertEquals(OutboxStatus.COMPLETED, event.getStatus());
        assertNotNull(event.getProcessedAt());
        assertNull(event.getLockedAt());
        assertNull(event.getLockedBy());
    }

    @ParameterizedTest
    @DisplayName("Should throw exception when event is not processing")
    @EnumSource(
            value = OutboxStatus.class,
            names = {"PENDING", "COMPLETED"}
    )
    void shouldThrowExceptionWhenEventIsNotProcessing(OutboxStatus status) {
        OutboxEvent invalidEvent = createEventInState(status);

        assertThrows(
                IllegalStateException.class,
                invalidEvent::markCompleted
        );

        assertEquals(status, invalidEvent.getStatus());
    }
}
