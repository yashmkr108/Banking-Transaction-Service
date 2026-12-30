
package com.yash.banking_transaction_service.service;

import com.yash.banking_transaction_service.entity.IdempotencyRecord;
import com.yash.banking_transaction_service.enums.IdempotencyStatus;
import com.yash.banking_transaction_service.repository.IdempotencyRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private IdempotencyRecordRepository repository;

    @InjectMocks
    private IdempotencyService idempotencyService;

    private String key;
    private String fingerprint;

    @BeforeEach
    void setUp() {
        key = "key-123";
        fingerprint = "fingerprint-123";
    }

    // ---------------- createRecord() ----------------

    @Test
    void shouldCreateAndSaveRecordSuccessfully() {

        when(repository.save(any(IdempotencyRecord.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IdempotencyRecord result =
                idempotencyService.createRecord(key, fingerprint);

        ArgumentCaptor<IdempotencyRecord> captor =
                ArgumentCaptor.forClass(IdempotencyRecord.class);

        verify(repository).save(captor.capture());

        IdempotencyRecord savedRecord = captor.getValue();

        assertSame(savedRecord, result);
        assertEquals(key, savedRecord.getIdempotencyKey());
        assertEquals(fingerprint, savedRecord.getRequestFingerprint());
    }

    // ---------------- findRecord() ----------------

    @Test
    void shouldReturnRecordWhenFound() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, fingerprint);

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        Optional<IdempotencyRecord> result =
                idempotencyService.findRecord(key);

        assertTrue(result.isPresent());
        assertSame(record, result.get());

        verify(repository).findByIdempotencyKey(key);
    }

    @Test
    void shouldReturnEmptyWhenRecordNotFound() {

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.empty());

        Optional<IdempotencyRecord> result =
                idempotencyService.findRecord(key);

        assertTrue(result.isEmpty());

        verify(repository).findByIdempotencyKey(key);
    }

    // ---------------- markCompleted() ----------------

    @Test
    void shouldMarkRecordAsCompletedSuccessfully() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, fingerprint);

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        idempotencyService.markCompleted(key);

        assertEquals(
                IdempotencyStatus.COMPLETED,
                record.getStatus()
        );

        verify(repository).findByIdempotencyKey(key);
    }

    @Test
    void shouldThrowExceptionWhenRecordNotFoundDuringCompletion() {

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> idempotencyService.markCompleted(key)
        );

        assertEquals("Idempotency record not found", exception.getMessage());

        verify(repository).findByIdempotencyKey(key);
    }

    @Test
    void shouldThrowExceptionWhenRecordIsNotProcessingDuringCompletion() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, fingerprint);

        record.complete();

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        assertThrows(
                IllegalStateException.class,
                () -> idempotencyService.markCompleted(key)
        );

        assertEquals(
                IdempotencyStatus.COMPLETED,
                record.getStatus()
        );
    }

    // ---------------- markFailed() ----------------

    @Test
    void shouldMarkRecordAsFailedSuccessfully() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, fingerprint);

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        idempotencyService.markFailed(key);

        assertEquals(
                IdempotencyStatus.FAILED,
                record.getStatus()
        );

        verify(repository).findByIdempotencyKey(key);
    }

    @Test
    void shouldThrowExceptionWhenRecordNotFoundDuringFailure() {

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> idempotencyService.markFailed(key)
        );

        assertEquals("Idempotency record not found", exception.getMessage());

        verify(repository).findByIdempotencyKey(key);
    }

    @Test
    void shouldThrowExceptionWhenRecordIsNotProcessingDuringFailure() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, fingerprint);

        record.complete();

        when(repository.findByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        assertThrows(
                IllegalStateException.class,
                () -> idempotencyService.markFailed(key)
        );

        assertEquals(
                IdempotencyStatus.COMPLETED,
                record.getStatus()
        );
    }
}
