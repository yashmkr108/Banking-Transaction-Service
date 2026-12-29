package com.yash.banking_transaction_service.service;

import com.yash.banking_transaction_service.exceptions.transfer.InvalidTransferStatusException;
import com.yash.banking_transaction_service.exceptions.transfer.TransferExecutionException;
import com.yash.banking_transaction_service.exceptions.transfer.TransferNotFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.yash.banking_transaction_service.dto.CreateTransferRequest;
import com.yash.banking_transaction_service.dto.TransferCompletedEmailPayload;
import com.yash.banking_transaction_service.dto.TransferResponse;
import com.yash.banking_transaction_service.entity.*;
import com.yash.banking_transaction_service.enums.*;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import javax.swing.text.html.Option;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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

    @Nested
    @DisplayName("Create Transfer Tests")
    class CreateTransferTests {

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

            assertEquals(
                    BigDecimal.ZERO,
                    sourceAccount.getReservedBalance()
            );
        }

        @Test
        @DisplayName("Transfer creation should throw access denied exception when the source account not found")
        void shouldThrowAccessDeniedExceptionWhenSourceAccountNotFound() {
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

            verify(accountRepository, never()).findByAccountNumber(request.destinationAccountNumber());
        }

        @Test
        @DisplayName("Transfer creation should throw error when the destination account not found")
        void shouldThrowErrorWhenDestinationAccountNotFoundWhileCreating() {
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

            assertEquals(BigDecimal.ZERO, sourceAccount.getReservedBalance());
        }

        @Test
        @DisplayName("Transfer creation should throw error when the source account is not active")
        void shouldThrowInactiveAccountExceptionWhenSourceAccountIsInactive() {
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


            // Act
            assertThrows(
                    InactiveAccountException.class,
                    () -> transferService.createTransfer(
                            request,
                            idempotencyKey,
                            authenticatedEmail
                    )
            );

            // verify and Assert
            verify(accountRepository).findByAccountNumberAndUserEmailForUpdate(
                    request.sourceAccountNumber(),
                    authenticatedEmail
            );
            verify(accountRepository).findByAccountNumber(
                    request.destinationAccountNumber()
            );

            assertEquals(
                    BigDecimal.ZERO,
                    sourceAccount.getReservedBalance()
            );
        }

        @Test
        @DisplayName("Transfer creation should throw error when the destination account is not active")
        void shouldThrowInactiveAccountExceptionWhenDestinationAccountIsInactive() {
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

            assertEquals(
                    BigDecimal.ZERO,
                    sourceAccount.getReservedBalance()
            );
        }

        @Test
        @DisplayName("When source and destination account are same should throw SameAccountTransferException")
        void shouldThrowSameAccountTransferExceptionWhenSourceAndDestinationAccountAreSame() {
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

            verify(accountRepository, never()).findByAccountNumberAndUserEmailForUpdate(
                    request.sourceAccountNumber(),
                    authenticatedEmail
            );
            verify(accountRepository, never()).findByAccountNumber(
                    request.destinationAccountNumber()
            );
        }
    }

    @Nested
    @DisplayName("Execute Transfer Tests")
    class ExecuteTransferTests {

        private Transfer transfer;
        private Account sourceAccount;
        private Account destinationAccount;
        private String reference;

        @BeforeEach
        void setup() {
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
            reference = "TRF-1000001";

            BigDecimal amount = new BigDecimal("1000");

            sourceAccount.deposit(amount);
            sourceAccount.reserve(amount);

            transfer = new Transfer(
                    reference,
                    sourceAccount,
                    destinationAccount,
                    amount
            );

            // This is practical for unit tests when IDs are generated by JPA and you don't want to involve a database.
            ReflectionTestUtils.setField(sourceAccount, "id", 1L);
            ReflectionTestUtils.setField(destinationAccount, "id", 2L);
        }

        @Test
        @DisplayName("Should execute transfer")
        void shouldExecuteTransfer() throws Exception {

            // Arrange: Stubbing
            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.of(sourceAccount));

            when(accountRepository.findByIdForUpdate(destinationAccount.getId()))
                    .thenReturn(Optional.of(destinationAccount));

            ArgumentCaptor<Ledger> ledgerCaptor =
                    ArgumentCaptor.forClass(Ledger.class);

            when(objectMapper.writeValueAsString(
                    any(TransferCompletedEmailPayload.class)))
                    .thenReturn("{\"reference\":\"TRF-1000001\"}");

            TransferResponse expectedResponse = mock(TransferResponse.class);

            when(transferMapper.toResponse(transfer))
                    .thenReturn(expectedResponse);

            // Act
            TransferResponse actualResponse =
                    transferService.executeTransfer(reference);

            // Assert: Transfer and account states
            assertEquals(TransferStatus.COMPLETED, transfer.getStatus());

            assertEquals(new BigDecimal("0"), sourceAccount.getBalance());
            assertEquals(new BigDecimal("0"), sourceAccount.getReservedBalance());

            assertEquals(new BigDecimal("1000"), destinationAccount.getBalance());

            // Assert: Ledger entries
            verify(ledgerEntryRepository, times(2))
                    .save(ledgerCaptor.capture());

            List<Ledger> savedEntries = ledgerCaptor.getAllValues();

            Ledger debitEntry = savedEntries.get(0);
            Ledger creditEntry = savedEntries.get(1);

            assertEquals(LedgerEntryType.DEBIT, debitEntry.getType());
            assertEquals(LedgerEntryType.CREDIT, creditEntry.getType());

            assertEquals(sourceAccount, debitEntry.getAccount());
            assertEquals(destinationAccount, creditEntry.getAccount());

            assertEquals(transfer, debitEntry.getTransfer());
            assertEquals(transfer, creditEntry.getTransfer());

            assertEquals(transfer.getAmount(), debitEntry.getAmount());
            assertEquals(transfer.getAmount(), creditEntry.getAmount());

            // Verify: Outbox event
            verify(outboxService).create(
                    eq(OutboxEventType.TRANSFER_COMPLETED),
                    eq("TRANSFER"),
                    eq(reference),
                    eq("{\"reference\":\"TRF-1000001\"}")
            );

            // Verify: Audit record
            verify(auditService).record(
                    eq(AuditAction.TRANSFER_COMPLETED),
                    eq(reference),
                    eq(AuditStatus.SUCCESS),
                    eq("Transfer completed successfully")
            );

            // Assert: Returned response
            assertSame(expectedResponse, actualResponse);

            // Verify: Account lock order
            InOrder inOrder = inOrder(accountRepository);

            inOrder.verify(accountRepository).findByIdForUpdate(1L);
            inOrder.verify(accountRepository).findByIdForUpdate(2L);
        }

        @Test
        @DisplayName("Should throw InvalidTransferStatusException when transfer status is not pending")
        void shouldThrowInvalidTransferStatusExceptionWhenTransferStatusIsNotPending() {

            // Arrange
            transfer.fail();

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            // Act & Assert
            assertThrows(
                    InvalidTransferStatusException.class,
                    () -> transferService.executeTransfer(reference)
            );

            // Verify
            verify(accountRepository, never())
                    .findByIdForUpdate(sourceAccount.getId());

            assertEquals(TransferStatus.FAILED, transfer.getStatus());
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when source account is not found")
        void shouldThrowAccountNotFoundExceptionWhenSourceAccountIsNotFound() {
            // Arrange: Stubbing
            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> transferService.executeTransfer(reference)
            );

            verify(accountRepository).findByIdForUpdate(sourceAccount.getId());
            verify(accountRepository, never()).findByIdForUpdate(destinationAccount.getId());

            assertEquals(TransferStatus.PENDING, transfer.getStatus());
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when destination account is not found")
        void shouldThrowAccountNotFoundExceptionWhenDestinationAccountIsNotFound() {
            // Arrange : stubbing
            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.of(sourceAccount));

            when(accountRepository.findByIdForUpdate(destinationAccount.getId()))
                    .thenReturn(Optional.empty());

            // Act
            assertThrows(
                    AccountNotFoundException.class,
                    () -> transferService.executeTransfer(reference)
            );

            // Verify and assert
            verify(accountRepository).findByIdForUpdate(sourceAccount.getId());
            verify(accountRepository).findByIdForUpdate(destinationAccount.getId());

            assertEquals(TransferStatus.PENDING, transfer.getStatus());
            assertEquals(new BigDecimal("1000"), sourceAccount.getBalance());
            assertEquals(new BigDecimal("1000"), sourceAccount.getReservedBalance());
            assertEquals(BigDecimal.ZERO, destinationAccount.getBalance());
        }

        @Test
        @DisplayName("Should throw TransferExecutionException when source account is inactive")
        void shouldThrowTransferExecutionExceptionWhenSourceAccountIsInactive() {

            // Arrange
            sourceAccount.close();

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.of(sourceAccount));

            when(accountRepository.findByIdForUpdate(destinationAccount.getId()))
                    .thenReturn(Optional.of(destinationAccount));

            // Act & Assert
            assertThrows(
                    TransferExecutionException.class,
                    () -> transferService.executeTransfer(reference)
            );

            // Verify
            assertEquals(TransferStatus.PENDING, transfer.getStatus());

            assertEquals(new BigDecimal("1000"), sourceAccount.getBalance());
            assertEquals(new BigDecimal("1000"), sourceAccount.getReservedBalance());
            assertEquals(BigDecimal.ZERO, destinationAccount.getBalance());

            verify(ledgerEntryRepository, never()).save(any(Ledger.class));
        }

        @Test
        @DisplayName("Should throw TransferExecutionException when destination account is inactive")
        void shouldThrowTransferExecutionExceptionWhenDestinationAccountIsInactive() {

            // Arrange
            destinationAccount.block();

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.of(sourceAccount));

            when(accountRepository.findByIdForUpdate(destinationAccount.getId()))
                    .thenReturn(Optional.of(destinationAccount));

            // Act & Assert
            assertThrows(
                    TransferExecutionException.class,
                    () -> transferService.executeTransfer(reference)
            );

            // Verify
            assertEquals(TransferStatus.PENDING, transfer.getStatus());

            assertEquals(new BigDecimal("1000"), sourceAccount.getBalance());
            assertEquals(new BigDecimal("1000"), sourceAccount.getReservedBalance());
            assertEquals(BigDecimal.ZERO, destinationAccount.getBalance());

            verify(ledgerEntryRepository, never()).save(any(Ledger.class));
        }

        @Test
        @DisplayName("Should throw TransferExecutionException when JSON serialization fails")
        void shouldThrowTransferExecutionExceptionWhenJsonSerializationFails() throws Exception {

            // Arrange
            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.of(sourceAccount));

            when(accountRepository.findByIdForUpdate(destinationAccount.getId()))
                    .thenReturn(Optional.of(destinationAccount));

            when(objectMapper.writeValueAsString(
                    any(TransferCompletedEmailPayload.class)))
                    .thenThrow(new JacksonException("Serialization failed") {
                    });

            // Act & Assert
            assertThrows(
                    TransferExecutionException.class,
                    () -> transferService.executeTransfer(reference)
            );

            // Verify
            verify(objectMapper).writeValueAsString(
                    any(TransferCompletedEmailPayload.class));

            verify(outboxService, never()).create(
                    any(), anyString(), anyString(), anyString());

            verify(auditService, never()).record(
                    any(), anyString(), any(), anyString());

            // State assertions
            assertEquals(TransferStatus.COMPLETED, transfer.getStatus());

            assertEquals(BigDecimal.ZERO, sourceAccount.getBalance());
            assertEquals(BigDecimal.ZERO, sourceAccount.getReservedBalance());

            assertEquals(new BigDecimal("1000"), destinationAccount.getBalance());

            verify(ledgerEntryRepository, times(2)).save(any(Ledger.class));
        }

        @Test
        @DisplayName("Should lock accounts in ascending ID order when source account ID is greater")
        void shouldLockAccountsInAscendingIdOrderWhenSourceAccountIdIsGreater() {

            // Arrange: Reverse account IDs
            ReflectionTestUtils.setField(sourceAccount, "id", 2L);
            ReflectionTestUtils.setField(destinationAccount, "id", 1L);

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            // ID 1 belongs to destination account
            when(accountRepository.findByIdForUpdate(1L))
                    .thenReturn(Optional.of(destinationAccount));

            // ID 2 belongs to source account
            when(accountRepository.findByIdForUpdate(2L))
                    .thenReturn(Optional.of(sourceAccount));

            when(objectMapper.writeValueAsString(
                    any(TransferCompletedEmailPayload.class)))
                    .thenReturn("{\"reference\":\"TRF-1000001\"}");

            TransferResponse expectedResponse = mock(TransferResponse.class);

            when(transferMapper.toResponse(transfer))
                    .thenReturn(expectedResponse);

            // Act
            TransferResponse actualResponse =
                    transferService.executeTransfer(reference);

            // Assert: Transfer completed
            assertEquals(TransferStatus.COMPLETED, transfer.getStatus());

            assertEquals(BigDecimal.ZERO, sourceAccount.getBalance());
            assertEquals(BigDecimal.ZERO, sourceAccount.getReservedBalance());

            assertEquals(new BigDecimal("1000"), destinationAccount.getBalance());

            assertSame(expectedResponse, actualResponse);

            // Verify: Accounts locked in ascending ID order
            InOrder inOrder = inOrder(accountRepository);

            inOrder.verify(accountRepository).findByIdForUpdate(1L);
            inOrder.verify(accountRepository).findByIdForUpdate(2L);
        }
    }

    @Nested
    @DisplayName("Fail Transfer tests")
    class FailTransferTests {

        private Account sourceAccount;
        private Transfer transfer;
        private String reference;

        @BeforeEach
        void setup() {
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
            Account destinationAccount = new Account(destinationAccountUser, "10000002");
            reference = "TRF-1000001";

            BigDecimal amount = new BigDecimal("1000");

            sourceAccount.deposit(amount);
            sourceAccount.reserve(amount);

            transfer = new Transfer(
                    reference,
                    sourceAccount,
                    destinationAccount,
                    amount
            );

            // This is practical for unit tests when IDs are generated by JPA and you don't want to involve a database.
            ReflectionTestUtils.setField(sourceAccount, "id", 1L);
            ReflectionTestUtils.setField(destinationAccount, "id", 2L);
        }

        @Test
        @DisplayName("Should fail transfer and release source account reservation")
        void shouldFailTransferAndReleaseSourceAccountReservation() {

            // Arrange : stubbing
            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));
            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.of(sourceAccount));
            TransferResponse expectedTransferResponse = mock(TransferResponse.class);
            when(transferMapper.toResponse(transfer))
                    .thenReturn(expectedTransferResponse);

            // Act
            TransferResponse actualTransferResponse = transferService.failTransfer(reference);

            // Assert
            assertSame(expectedTransferResponse, actualTransferResponse);
            assertEquals(TransferStatus.FAILED, transfer.getStatus());
            assertEquals(new BigDecimal("1000"), sourceAccount.getBalance());
            assertEquals(BigDecimal.ZERO, sourceAccount.getReservedBalance());

            verify(transferRepository).findByReferenceForUpdate(reference);
            verify(accountRepository).findByIdForUpdate(sourceAccount.getId());
            verify(auditService).record(
                    eq(AuditAction.TRANSFER_FAILED),
                    eq(reference),
                    eq(AuditStatus.FAILURE),
                    eq("Transfer failed")
            );
            verify(transferMapper).toResponse(transfer);
        }

        @Test
        @DisplayName("Should throw TransferNotFoundException when transfer is not found")
        void shouldThrowTransferNotFoundExceptionWhenTransferIsNotFound() {

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.empty());

            assertThrows(
                    TransferNotFoundException.class,
                    () -> transferService.failTransfer(reference)
            );

            verify(transferRepository).findByReferenceForUpdate(reference);

            verify(accountRepository, never())
                    .findByIdForUpdate(anyLong());
        }

        @Test
        @DisplayName("Should throw InvalidTransferStatusException when transfer is already completed")
        void shouldThrowInvalidTransferStatusExceptionWhenTransferIsCompleted() {

            transfer.complete();

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            assertThrows(
                    InvalidTransferStatusException.class,
                    () -> transferService.failTransfer(reference)
            );

            verify(accountRepository, never())
                    .findByIdForUpdate(anyLong());

        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when source account is not found")
        void shouldThrowAccountNotFoundExceptionWhenSourceAccountIsNotFound() {

            when(transferRepository.findByReferenceForUpdate(reference))
                    .thenReturn(Optional.of(transfer));

            when(accountRepository.findByIdForUpdate(sourceAccount.getId()))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> transferService.failTransfer(reference)
            );

            assertEquals(TransferStatus.PENDING, transfer.getStatus());
            assertEquals(new BigDecimal("1000"), sourceAccount.getBalance());
            assertEquals(new BigDecimal("1000"), sourceAccount.getReservedBalance());

            verify(auditService, never())
                    .record(any(), anyString(), any(), anyString());

        }
    }

    @Nested
    @DisplayName("Get Transfer Tests")
    class GetTransferTests {

        private String reference;
        private Transfer transfer;

        @BeforeEach
        void setup() {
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
            Account destinationAccount = new Account(destinationAccountUser, "10000002");
            reference = "TRF-1000001";

            BigDecimal amount = new BigDecimal("1000");

            sourceAccount.deposit(amount);
            sourceAccount.reserve(amount);

            transfer = new Transfer(
                    reference,
                    sourceAccount,
                    destinationAccount,
                    amount
            );

            // This is practical for unit tests when IDs are generated by JPA and you don't want to involve a database.
            ReflectionTestUtils.setField(sourceAccount, "id", 1L);
            ReflectionTestUtils.setField(destinationAccount, "id", 2L);
        }

        // getTransferByReference() tests

        @Test
        @DisplayName("Should return transfer response when transfer is found")
        void shouldReturnTransferResponseWhenTransferIsFound() {

            // Arrange
            when(transferRepository.findByReference(reference))
                    .thenReturn(Optional.of(transfer));

            TransferResponse expectedResponse = mock(TransferResponse.class);

            when(transferMapper.toResponse(transfer))
                    .thenReturn(expectedResponse);

            // Act
            TransferResponse actualResponse =
                    transferService.getTransferByReference(reference);

            // Assert
            assertSame(expectedResponse, actualResponse);

            verify(transferRepository).findByReference(reference);
            verify(transferMapper).toResponse(transfer);
        }

        @Test
        @DisplayName("Should throw TransferNotFoundException when transfer is not found")
        void shouldThrowTransferNotFoundExceptionWhenTransferIsNotFound() {

            // Arrange
            when(transferRepository.findByReference(reference))
                    .thenReturn(Optional.empty());

            // Act & Assert
            assertThrows(
                    TransferNotFoundException.class,
                    () -> transferService.getTransferByReference(reference)
            );

            verify(transferRepository).findByReference(reference);

            verify(transferMapper, never())
                    .toResponse(any(Transfer.class));
        }

        // getTransfer() tests

        @Test
        @DisplayName("Should return transfer when transfer is found")
        void shouldReturnTransferWhenTransferIsFound() {

            // Arrange
            when(transferRepository.findByReference(reference))
                    .thenReturn(Optional.of(transfer));

            // Act
            Transfer actualTransfer = transferService.getTransfer(reference);

            // Assert
            assertSame(transfer, actualTransfer);

            verify(transferRepository).findByReference(reference);
        }

        @Test
        @DisplayName("Should throw TransferNotFoundException when transfer is not found while get transfer")
        void shouldThrowTransferNotFoundExceptionWhenTransferIsNotFoundWhileGetTransfer() {

            // Arrange
            when(transferRepository.findByReference(reference))
                    .thenReturn(Optional.empty());

            // Act & Assert
            assertThrows(
                    TransferNotFoundException.class,
                    () -> transferService.getTransfer(reference)
            );

            verify(transferRepository).findByReference(reference);
        }

    }
}
