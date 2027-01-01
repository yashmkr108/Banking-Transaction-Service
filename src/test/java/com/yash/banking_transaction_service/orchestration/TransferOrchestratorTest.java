
package com.yash.banking_transaction_service.orchestration;

import com.yash.banking_transaction_service.dto.CreateTransferRequest;
import com.yash.banking_transaction_service.dto.TransferResponse;
import com.yash.banking_transaction_service.entity.IdempotencyRecord;
import com.yash.banking_transaction_service.entity.Transfer;
import com.yash.banking_transaction_service.enums.IdempotencyStatus;
import com.yash.banking_transaction_service.enums.TransferStatus;
import com.yash.banking_transaction_service.exceptions.idempotency.IdempotencyConflictException;
import com.yash.banking_transaction_service.exceptions.idempotency.IdempotencyInProgressException;
import com.yash.banking_transaction_service.exceptions.transfer.TransferExecutionException;
import com.yash.banking_transaction_service.generator.RequestFingerprintGenerator;
import com.yash.banking_transaction_service.mapper.TransferMapper;
import com.yash.banking_transaction_service.repository.UserRepository;
import com.yash.banking_transaction_service.service.IdempotencyService;
import com.yash.banking_transaction_service.service.TransferService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferOrchestratorTest {

    @Mock
    private TransferService transferService;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private RequestFingerprintGenerator fingerprintGenerator;

    @Mock
    private TransferMapper transferMapper;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TransferOrchestrator transferOrchestrator;

    private Authentication authentication;
    private CreateTransferRequest request;

    private final String email = "john@example.com";
    private final String idempotencyKey = "key-123";
    private final String fingerprint = "fingerprint-123";
    private final String reference = "TRF-123";

    @BeforeEach
    void setUp() {
        authentication = mock(Authentication.class);
        request = mock(CreateTransferRequest.class);
    }

    private void authenticateAndGenerateFingerprint() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getName()).thenReturn(email);
        when(fingerprintGenerator.generate(request)).thenReturn(fingerprint);
    }

    private void simulateDuplicateRequest(IdempotencyRecord existing) {
        authenticateAndGenerateFingerprint();

        when(transferService.createTransfer(
                request, idempotencyKey, email
        )).thenThrow(new DataIntegrityViolationException("Duplicate key"));

        when(idempotencyService.findRecord(idempotencyKey))
                .thenReturn(Optional.of(existing));

        when(existing.getRequestFingerprint()).thenReturn(fingerprint);
    }

    // Authentication tests

    @Test
    @DisplayName("Should reject null authentication")
    void shouldRejectNullAuthentication() {
        assertThrows(
                AccessDeniedException.class,
                () -> transferOrchestrator.createAndExecute(
                        null, idempotencyKey, request
                )
        );

        verifyNoInteractions(
                transferService, idempotencyService,
                fingerprintGenerator, transferMapper
        );
    }

    @Test
    @DisplayName("Should reject unauthenticated user")
    void shouldRejectUnauthenticatedUser() {
        when(authentication.isAuthenticated()).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                )
        );

        verifyNoInteractions(
                transferService, idempotencyService,
                fingerprintGenerator, transferMapper
        );
    }

    @Test
    @DisplayName("Should reject anonymous user")
    void shouldRejectAnonymousUser() {
        Authentication anonymous =
                mock(AnonymousAuthenticationToken.class);

        when(anonymous.isAuthenticated()).thenReturn(true);

        assertThrows(
                AccessDeniedException.class,
                () -> transferOrchestrator.createAndExecute(
                        anonymous, idempotencyKey, request
                )
        );

        verifyNoInteractions(
                transferService, idempotencyService,
                fingerprintGenerator, transferMapper
        );
    }

    // New transfer tests

    @Test
    @DisplayName("Should create and execute transfer successfully")
    void shouldCreateAndExecuteTransferSuccessfully() {
        TransferResponse createdTransfer = mock(TransferResponse.class);
        TransferResponse expectedResponse = mock(TransferResponse.class);

        authenticateAndGenerateFingerprint();

        when(transferService.createTransfer(
                request, idempotencyKey, email
        )).thenReturn(createdTransfer);

        when(createdTransfer.reference()).thenReturn(reference);

        when(transferService.executeTransfer(reference))
                .thenReturn(expectedResponse);

        TransferResponse result =
                transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                );

        assertSame(expectedResponse, result);

        verify(transferService).createTransfer(
                request, idempotencyKey, email
        );
        verify(transferService).executeTransfer(reference);
        verify(idempotencyService).markCompleted(idempotencyKey);

        verify(idempotencyService, never()).markFailed(idempotencyKey);
    }

    @Test
    @DisplayName("Should fail transfer when execution fails")
    void shouldFailTransferWhenExecutionFails() {
        TransferResponse createdTransfer = mock(TransferResponse.class);
        TransferResponse failedResponse = mock(TransferResponse.class);

        authenticateAndGenerateFingerprint();

        when(transferService.createTransfer(
                request, idempotencyKey, email
        )).thenReturn(createdTransfer);

        when(createdTransfer.reference()).thenReturn(reference);

        when(transferService.executeTransfer(reference))
                .thenThrow(mock(TransferExecutionException.class));

        when(transferService.failTransfer(reference))
                .thenReturn(failedResponse);

        TransferResponse result =
                transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                );

        assertSame(failedResponse, result);

        verify(transferService).executeTransfer(reference);
        verify(transferService).failTransfer(reference);
        verify(idempotencyService).markFailed(idempotencyKey);

        verify(idempotencyService, never()).markCompleted(idempotencyKey);
    }

    // Duplicate request tests

    @Test
    @DisplayName("Should throw exception when duplicate record is missing")
    void shouldThrowExceptionWhenDuplicateRecordNotFound() {
        authenticateAndGenerateFingerprint();

        when(transferService.createTransfer(
                request, idempotencyKey, email
        )).thenThrow(new DataIntegrityViolationException("Duplicate key"));

        when(idempotencyService.findRecord(idempotencyKey))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                )
        );

        verify(transferService, never()).executeTransfer(any());
    }

    @Test
    @DisplayName("Should throw conflict when fingerprint is different")
    void shouldThrowConflictWhenFingerprintIsDifferent() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);

        simulateDuplicateRequest(existing);

        when(existing.getRequestFingerprint())
                .thenReturn("different-fingerprint");

        assertThrows(
                IdempotencyConflictException.class,
                () -> transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                )
        );

        verify(transferService, never()).getTransfer(any());
        verify(transferMapper, never()).toResponse(any());
    }

    @Test
    @DisplayName("Should return completed transfer for processing record")
    void shouldReturnCompletedTransferForProcessingRecord() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);
        Transfer existingTransfer = mock(Transfer.class);
        TransferResponse expectedResponse = mock(TransferResponse.class);

        simulateDuplicateRequest(existing);

        when(existing.getStatus()).thenReturn(IdempotencyStatus.PROCESSING);
        when(existing.getTransferReference()).thenReturn(reference);

        when(transferService.getTransfer(reference))
                .thenReturn(existingTransfer);

        when(existingTransfer.getStatus()).thenReturn(TransferStatus.COMPLETED);

        when(transferMapper.toResponse(existingTransfer))
                .thenReturn(expectedResponse);

        TransferResponse result =
                transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                );

        assertSame(expectedResponse, result);

        verify(idempotencyService).markCompleted(idempotencyKey);
        verify(transferMapper).toResponse(existingTransfer);
    }

    @Test
    @DisplayName("Should return failed transfer for processing record")
    void shouldReturnFailedTransferForProcessingRecord() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);
        Transfer existingTransfer = mock(Transfer.class);
        TransferResponse expectedResponse = mock(TransferResponse.class);

        simulateDuplicateRequest(existing);

        when(existing.getStatus()).thenReturn(IdempotencyStatus.PROCESSING);
        when(existing.getTransferReference()).thenReturn(reference);

        when(transferService.getTransfer(reference))
                .thenReturn(existingTransfer);

        when(existingTransfer.getStatus()).thenReturn(TransferStatus.FAILED);

        when(transferMapper.toResponse(existingTransfer))
                .thenReturn(expectedResponse);

        TransferResponse result =
                transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                );

        assertSame(expectedResponse, result);

        verify(idempotencyService).markFailed(idempotencyKey);
        verify(transferMapper).toResponse(existingTransfer);
    }

    @Test
    @DisplayName("Should throw exception when duplicate transfer is pending")
    void shouldThrowExceptionWhenTransferIsPending() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);
        Transfer existingTransfer = mock(Transfer.class);

        simulateDuplicateRequest(existing);

        when(existing.getStatus()).thenReturn(IdempotencyStatus.PROCESSING);
        when(existing.getTransferReference()).thenReturn(reference);

        when(transferService.getTransfer(reference))
                .thenReturn(existingTransfer);

        when(existingTransfer.getStatus()).thenReturn(TransferStatus.PENDING);

        assertThrows(
                IdempotencyInProgressException.class,
                () -> transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                )
        );

        verify(idempotencyService, never()).markCompleted(any());
        verify(idempotencyService, never()).markFailed(any());
    }

    @Test
    @DisplayName("Should return existing transfer when record is completed")
    void shouldReturnExistingTransferWhenRecordIsCompleted() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);
        TransferResponse expectedResponse = mock(TransferResponse.class);

        simulateDuplicateRequest(existing);

        when(existing.getStatus()).thenReturn(IdempotencyStatus.COMPLETED);
        when(existing.getTransferReference()).thenReturn(reference);

        when(transferService.getTransferByReference(reference))
                .thenReturn(expectedResponse);

        TransferResponse result =
                transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                );

        assertSame(expectedResponse, result);

        verify(transferService).getTransferByReference(reference);
        verify(transferService, never()).executeTransfer(any());
    }

    @Test
    @DisplayName("Should return existing transfer when record is failed")
    void shouldReturnExistingTransferWhenRecordIsFailed() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);
        TransferResponse expectedResponse = mock(TransferResponse.class);

        simulateDuplicateRequest(existing);

        when(existing.getStatus()).thenReturn(IdempotencyStatus.FAILED);
        when(existing.getTransferReference()).thenReturn(reference);

        when(transferService.getTransferByReference(reference))
                .thenReturn(expectedResponse);

        TransferResponse result =
                transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                );

        assertSame(expectedResponse, result);

        verify(transferService).getTransferByReference(reference);
        verify(transferService, never()).executeTransfer(any());
    }

    @Test
    @DisplayName("Should throw exception when idempotency status is unhandled")
    void shouldThrowExceptionForUnhandledIdempotencyStatus() {
        IdempotencyRecord existing = mock(IdempotencyRecord.class);

        simulateDuplicateRequest(existing);

        when(existing.getStatus()).thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> transferOrchestrator.createAndExecute(
                        authentication, idempotencyKey, request
                )
        );

        verify(transferService, never()).executeTransfer(any());
    }
}