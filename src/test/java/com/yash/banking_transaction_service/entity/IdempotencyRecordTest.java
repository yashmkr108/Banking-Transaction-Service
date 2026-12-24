package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.IdempotencyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

public class IdempotencyRecordTest {
    private IdempotencyRecord record;

    @BeforeEach
    void setUp() {
        record = new IdempotencyRecord("abc-123", "fingerprint");
    }

    // Constructor
    @Test
    void shouldConstructRecord() {
        assertEquals("abc-123", record.getIdempotencyKey());
        assertEquals("fingerprint", record.getRequestFingerprint());
        assertEquals(IdempotencyStatus.PROCESSING, record.getStatus());
        assertNotNull(record.getCreatedAt());
        assertNotNull(record.getUpdatedAt());
        assertEquals(record.getUpdatedAt(),
                record.getCreatedAt(),
                "initially created at and updated at will be same"
        );
    }

    // Attach Transfer
    @Test
    void shouldAttachTransfer(){
        Instant prevUpdatedAt = record.getUpdatedAt();
        record.attachTransfer("TR-101");

        assertEquals("TR-101",record.getTransferReference());
        assertTrue(prevUpdatedAt.isBefore(record.getUpdatedAt()));
    }

    // Complete
    @Test
    @DisplayName("Only processing record can be completed")
    void onlyProcessingRecordCanBeCompleted() {
        Instant prevUpdatedAt = record.getUpdatedAt();

        record.complete();

        assertEquals(IdempotencyStatus.COMPLETED, record.getStatus());
        assertTrue(record.getUpdatedAt().isAfter(prevUpdatedAt));
    }

    @Test
    @DisplayName("Should throw error on changing status of record failed to completed")
    void shouldThrowErrorOnChangingStatusOfRecordFailedToCompleted() {
        record.fail();
        assertThrows(
                IllegalStateException.class,
                () -> record.complete()
        );
        assertEquals(IdempotencyStatus.FAILED, record.getStatus());
    }

    @Test
    @DisplayName("Should throw error on changing status of record completed to completed")
    void shouldThrowErrorOnChangingStatusOfRecordCompletedToCompleted() {
        record.complete();
        assertThrows(
                IllegalStateException.class,
                () -> record.complete()
        );
        assertEquals(IdempotencyStatus.COMPLETED, record.getStatus());
    }

    // Fail
    @Test
    @DisplayName("Only pending record can be failed")
    void onlyPendingRecordCanBeFailed() {
        Instant prevUpdatedAt = record.getUpdatedAt();

        record.fail();

        assertEquals(IdempotencyStatus.FAILED, record.getStatus());
        assertTrue(record.getUpdatedAt().isAfter(prevUpdatedAt));
    }

    @Test
    @DisplayName("Should throw error on changing status of record completed to failed")
    void shouldThrowErrorOnChangingStatusOfRecordCompletedToFailed() {
        record.complete();
        assertThrows(
                IllegalStateException.class,
                () -> record.fail()
        );
        assertEquals(IdempotencyStatus.COMPLETED, record.getStatus());
    }

    @Test
    @DisplayName("Should throw error on changing status of record failed to failed")
    void shouldThrowErrorOnChangingStatusOfRecordFailedToFailed() {
        record.fail();
        assertThrows(
                IllegalStateException.class,
                () -> record.fail()
        );
        assertEquals(IdempotencyStatus.FAILED, record.getStatus());
    }
}
