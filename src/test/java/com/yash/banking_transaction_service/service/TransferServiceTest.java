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
import com.yash.banking_transaction_service.exceptions.account.AccountNotFoundException;
import com.yash.banking_transaction_service.exceptions.account.InactiveAccountException;
import com.yash.banking_transaction_service.exceptions.account.InsufficientAvailableBalanceException;
import com.yash.banking_transaction_service.exceptions.transfer.SameAccountTransferException;
import com.yash.banking_transaction_service.generator.RequestFingerprintGenerator;
import com.yash.banking_transaction_service.generator.TransferReferenceGenerator;
import com.yash.banking_transaction_service.mapper.TransferMapper;
import com.yash.banking_transaction_service.repository.AccountRepository;
import com.yash.banking_transaction_service.repository.LedgerEntryRepository;
import com.yash.banking_transaction_service.repository.TransferRepository;
import com.yash.banking_transaction_service.service.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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

    private Account sourceAccount;
    private Account destinationAccount;

    @BeforeEach
    void setUp() {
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

        sourceAccount = new Account(sourceAccountUser, "10000001");
        destinationAccount = new Account(destinationAccountUser, "10000002");
    }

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

        sourceAccount.deposit(new BigDecimal("5000"));


        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );
        Instant now = Instant.now();
        TransferResponse expectedResponse = new TransferResponse(
                reference,
                "10000001",
                "10000002",
                new BigDecimal("1000"),
                TransferStatus.PENDING,
                now,
                now
        );

        ArgumentCaptor<Transfer> captor =
                ArgumentCaptor.forClass(Transfer.class);

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        )).thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumber(request.destinationAccountNumber()))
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

        verify(fingerprintGenerator).generate(request);

        verify(idempotencyService).createRecord(
                idempotencyKey,
                fingerprint
        );

        verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );

        verify(accountRepository).findByAccountNumber(
                request.destinationAccountNumber()
        );

        assertEquals(
                request.amount(),
                sourceAccount.getReservedBalance()
        );


        verify(transferRepository).save(captor.capture());

        Transfer savedTransfer = captor.getValue();
        assertEquals(reference, savedTransfer.getReference());


        assertEquals(
                request.amount(),
                savedTransfer.getAmount()
        );

        assertEquals(reference, idempotencyRecord.getTransferReference());

        verify(transferReferenceGenerator).generate();

        verify(transferRepository).save(any(Transfer.class));

        verify(auditService).record(
                AuditAction.TRANSFER_CREATED,
                savedTransfer.getReference(),
                AuditStatus.SUCCESS,
                "Transfer created successfully"
        );

        assertEquals(expectedResponse, actualResponse);
        verify(transferMapper).toResponse(any(Transfer.class));
    }

    @Test
    @DisplayName("Transfer creation should throw error when insufficient error")
    void shouldThrowErrorWhenInsufficientBalanceWhileCreatingTransfer() {
        // Arrange
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("6000")
        );
        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john@gmail.com";
        String fingerprint = "fingerprint-123";

        sourceAccount.deposit(new BigDecimal("5000"));

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        // Stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(), authenticatedEmail)
        ).thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumber(request.destinationAccountNumber()))
                .thenReturn(Optional.of(destinationAccount));


        // Asset and verify
        assertThrows(
                InsufficientAvailableBalanceException.class,
                () -> transferService.createTransfer(
                        request,
                        idempotencyKey,
                        authenticatedEmail
                )
        );

        verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );

        verify(accountRepository).findByAccountNumber(
                request.destinationAccountNumber()
        );


        verify(transferReferenceGenerator, never()).generate();

        verify(transferRepository, never()).save(any(Transfer.class));

        assertNull(idempotencyRecord.getTransferReference());

        verify(auditService, never()).record(
                any(AuditAction.class),
                any(String.class),
                any(AuditStatus.class),
                any(String.class)
        );

        verify(transferMapper, never()).toResponse(any(Transfer.class));
    }

    @Test
    @DisplayName("Transfer creation should throw error when the source account not found")
    void shouldThrowErrorWhenSourceAccountNotFoundWhileCreating(){
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000")
        );
        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john-original@gmail.com";
        String fingerprint = "fingerprint-123";

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(), authenticatedEmail)
        ).thenReturn(Optional.empty());

        // verify and Assert
        assertThrows(
                AccessDeniedException.class,
                () -> transferService.createTransfer(
                        request,
                        idempotencyKey,
                        authenticatedEmail
                )
        );

        verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );

        verify(accountRepository,never()).findByAccountNumber(request.destinationAccountNumber());
        verify(transferReferenceGenerator, never()).generate();

        verify(transferRepository, never()).save(any(Transfer.class));

        assertNull(idempotencyRecord.getTransferReference());

        verify(auditService, never()).record(
                any(AuditAction.class),
                any(String.class),
                any(AuditStatus.class),
                any(String.class)
        );

        verify(transferMapper, never()).toResponse(any(Transfer.class));

    }

    @Test
    @DisplayName("Transfer creation should throw error when the destination account not found")
    void shouldThrowErrorWhenDestinationAccountNotFoundWhileCreating(){
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000")
        );
        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john@gmail.com";
        String fingerprint = "fingerprint-123";

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(), authenticatedEmail)
        ).thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumber(
                request.destinationAccountNumber())
        ).thenReturn(Optional.empty());

        // verify and Assert
        assertThrows(
                AccountNotFoundException.class,
                () -> transferService.createTransfer(
                        request,
                        idempotencyKey,
                        authenticatedEmail
                )
        );

        verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );
        verify(accountRepository).findByAccountNumber(
                request.destinationAccountNumber()
        );
        verify(transferReferenceGenerator, never()).generate();

        verify(transferRepository, never()).save(any(Transfer.class));

        assertNull(idempotencyRecord.getTransferReference());

        verify(auditService, never()).record(
                any(AuditAction.class),
                any(String.class),
                any(AuditStatus.class),
                any(String.class)
        );

        verify(transferMapper, never()).toResponse(any(Transfer.class));

    }

    @Test
    @DisplayName("Transfer creation should throw error when the source account is not active")
    void shouldThrowInactiveAccountExceptionWhenSourceAccountIsInactive(){
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000")
        );
        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john@gmail.com";
        String fingerprint = "fingerprint-123";
        sourceAccount.close();

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(), authenticatedEmail)
        ).thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumber(
                request.destinationAccountNumber())
        ).thenReturn(Optional.of(destinationAccount));

        // verify and Assert
        assertThrows(
                InactiveAccountException.class,
                () -> transferService.createTransfer(
                        request,
                        idempotencyKey,
                        authenticatedEmail
                )
        );

        verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );
        verify(accountRepository).findByAccountNumber(
                request.destinationAccountNumber()
        );
        verify(transferReferenceGenerator, never()).generate();

        verify(transferRepository, never()).save(any(Transfer.class));

        assertNull(idempotencyRecord.getTransferReference());

        verify(auditService, never()).record(
                any(AuditAction.class),
                any(String.class),
                any(AuditStatus.class),
                any(String.class)
        );

        verify(transferMapper, never()).toResponse(any(Transfer.class));

    }

    @Test
    @DisplayName("Transfer creation should throw error when the destination account is not active")
    void shouldThrowInactiveAccountExceptionWhenDestinationAccountIsInactive(){
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000")
        );
        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john@gmail.com";
        String fingerprint = "fingerprint-123";
        destinationAccount.block();

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);

        when(accountRepository.findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(), authenticatedEmail)
        ).thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumber(
                request.destinationAccountNumber())
        ).thenReturn(Optional.of(destinationAccount));

        // verify and Assert
        assertThrows(
                InactiveAccountException.class,
                () -> transferService.createTransfer(
                        request,
                        idempotencyKey,
                        authenticatedEmail
                )
        );

        verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );
        verify(accountRepository).findByAccountNumber(
                request.destinationAccountNumber()
        );
        verify(transferReferenceGenerator, never()).generate();

        verify(transferRepository, never()).save(any(Transfer.class));

        assertNull(idempotencyRecord.getTransferReference());

        verify(auditService, never()).record(
                any(AuditAction.class),
                any(String.class),
                any(AuditStatus.class),
                any(String.class)
        );

        verify(transferMapper, never()).toResponse(any(Transfer.class));

    }

    @Test
    @DisplayName("When source and destination account are same should throw SameAccountTransferException")
    void shouldThrowSameAccountTransferExceptionWhenSourceAndDestinationAccountAreSame(){
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000001",
                new BigDecimal("1000")
        );
        String idempotencyKey = "idem-123";
        String authenticatedEmail = "john@gmail.com";
        String fingerprint = "fingerprint-123";

        IdempotencyRecord idempotencyRecord = new IdempotencyRecord(
                idempotencyKey,
                fingerprint
        );

        // stubbing
        when(fingerprintGenerator.generate(request))
                .thenReturn(fingerprint);

        when(idempotencyService.createRecord(idempotencyKey, fingerprint))
                .thenReturn(idempotencyRecord);


        // verify and Assert
        assertThrows(
                SameAccountTransferException.class,
                () -> transferService.createTransfer(
                        request,
                        idempotencyKey,
                        authenticatedEmail
                )
        );

        verify(accountRepository,never()).findByAccountNumberAndUserEmailForUpdate(
                request.sourceAccountNumber(),
                authenticatedEmail
        );
        verify(accountRepository,never()).findByAccountNumber(
                request.destinationAccountNumber()
        );
        verify(transferReferenceGenerator, never()).generate();

        verify(transferRepository, never()).save(any(Transfer.class));

        assertNull(idempotencyRecord.getTransferReference());

        verify(auditService, never()).record(
                any(AuditAction.class),
                any(String.class),
                any(AuditStatus.class),
                any(String.class)
        );

        verify(transferMapper, never()).toResponse(any(Transfer.class));
    }

}
