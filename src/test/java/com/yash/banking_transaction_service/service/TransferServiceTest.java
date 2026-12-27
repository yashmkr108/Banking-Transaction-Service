package com.yash.banking_transaction_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yash.banking_transaction_service.dto.CreateTransferRequest;
import com.yash.banking_transaction_service.dto.TransferResponse;
import com.yash.banking_transaction_service.entity.Account;
import com.yash.banking_transaction_service.entity.IdempotencyRecord;
import com.yash.banking_transaction_service.entity.Transfer;
import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.enums.AuditAction;
import com.yash.banking_transaction_service.enums.AuditStatus;
import com.yash.banking_transaction_service.enums.TransferStatus;
import com.yash.banking_transaction_service.generator.RequestFingerprintGenerator;
import com.yash.banking_transaction_service.generator.TransferReferenceGenerator;
import com.yash.banking_transaction_service.mapper.TransferMapper;
import com.yash.banking_transaction_service.repository.AccountRepository;
import com.yash.banking_transaction_service.repository.LedgerEntryRepository;
import com.yash.banking_transaction_service.repository.TransferRepository;
import com.yash.banking_transaction_service.service.outbox.OutboxService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TransferServiceTest {
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private TransferRepository transferRepository;
    @Mock
    private TransferReferenceGenerator transferReferenceGenerator;
    @Mock
    private TransferMapper transferMapper;
    @Mock
    private LedgerEntryRepository ledgerEntryRepository;
    @Mock
    private IdempotencyService idempotencyService;
    @Mock
    private RequestFingerprintGenerator fingerprintGenerator;
    @Mock
    private AuditService auditService;
    @Mock
    private OutboxService outboxService;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private TransferService transferService;

    // Create transfer
    @Test
    @DisplayName("Should create a transfer successfully")
    void shouldCreateTransferSuccessfully() {
        // Arrange
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000")
        );

        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john@gmail.com";
        String fingerprint = "fingerprint-123";
        String reference = "TRF-20261227-ABC123";

        User sourceAccountUser = new User(
                "John Wick",
                "john@gmail.com",
                "password-hash"
        );

        User destinationAccountUser = new User(
                "John Tick",
                "johnT@gmail.com",
                "password-hash"
        );

        Account sourceAccount = new Account(sourceAccountUser, "10000001");
        sourceAccount.deposit(new BigDecimal("5000"));
        Account destinationAccount = new Account(destinationAccountUser, "10000002");
        String sourceAccountNumber = sourceAccount.getAccountNumber();
        String destinationAccountNumber = destinationAccount.getAccountNumber();

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        TransferResponse expectedResponse = new TransferResponse(
                reference,
                "10000001",
                "10000002",
                new BigDecimal("1000"),
                TransferStatus.PENDING,
                Instant.now(),
                Instant.now()
        );

        ArgumentCaptor<Transfer> captor =
                ArgumentCaptor.forClass(Transfer.class);

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                sourceAccountNumber,
                "john@gmail.com"
        )).thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumber(destinationAccountNumber))
                .thenReturn(Optional.of(destinationAccount));

        when(transferReferenceGenerator.generate()).thenReturn(reference);

        when(transferRepository.save(any(Transfer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(transferMapper.toResponse(any(Transfer.class)))
                .thenReturn(expectedResponse);


        // Act
        TransferResponse actualResponse = transferService.createTransfer(
                request,
                idempotencyKey,
                authenticatedEmail
        );

        // Assert
        assertEquals(expectedResponse, actualResponse);

        verify(fingerprintGenerator).generate(request);

        verify(idempotencyService).createRecord(
                idempotencyKey,
                fingerprint
        );

        verify(transferMapper).toResponse(any(Transfer.class));

        verify(transferRepository).save(captor.capture());

        Transfer savedTransfer = captor.getValue();
        assertEquals(reference, savedTransfer.getReference());

        assertEquals(
                new BigDecimal("1000"),
                sourceAccount.getReservedBalance()
        );

        assertEquals(
                new BigDecimal("1000"),
                savedTransfer.getAmount()
        );

        assertEquals(reference, idempotencyRecord.getTransferReference());

        verify(auditService).record(
                AuditAction.TRANSFER_CREATED,
                savedTransfer.getReference(),
                AuditStatus.SUCCESS,
                "Transfer created successfully"
        );
    }

}
