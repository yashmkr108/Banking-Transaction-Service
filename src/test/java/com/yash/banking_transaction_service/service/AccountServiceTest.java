package com.yash.banking_transaction_service.service;

import com.yash.banking_transaction_service.dto.AccountResponse;
import com.yash.banking_transaction_service.dto.DepositRequest;
import com.yash.banking_transaction_service.dto.WithdrawRequest;
import com.yash.banking_transaction_service.entity.Account;
import com.yash.banking_transaction_service.entity.User;
import com.yash.banking_transaction_service.enums.AccountStatus;
import com.yash.banking_transaction_service.enums.AuditAction;
import com.yash.banking_transaction_service.enums.AuditStatus;
import com.yash.banking_transaction_service.exceptions.account.AccountNotFoundException;
import com.yash.banking_transaction_service.exceptions.account.AccountStateException;
import com.yash.banking_transaction_service.exceptions.account.InsufficientAvailableBalanceException;
import com.yash.banking_transaction_service.exceptions.account.InvalidTransactionAmountException;
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.generator.AccountNumberGenerator;
import com.yash.banking_transaction_service.mapper.AccountMapper;
import com.yash.banking_transaction_service.repository.AccountRepository;
import com.yash.banking_transaction_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private AccountMapper accountMapper;

    @Mock
    private AccountNumberGenerator accountNumberGenerator;

    @Mock
    private AuditService auditService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AccountService accountService;


    @Nested
    @DisplayName("Create Account Tests")
    class CreateAccountTests {

        private User user;
        private Authentication authentication;
        private String email;
        private String accountNumber;

        @BeforeEach
        void setup() {
            email = "john@gmail.com";

            user = new User(
                    "John Wick",
                    email,
                    "password-hash"
            );

            authentication = mock(Authentication.class);
            accountNumber = "1000001";
        }

        @Test
        @DisplayName("Should create account successfully")
        void shouldCreateAccount() {
            // Arrange : stubbing
            when(authentication.isAuthenticated())
                    .thenReturn(true);
            when(authentication.getName())
                    .thenReturn(email);
            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));
            when(accountNumberGenerator.generate())
                    .thenReturn(accountNumber);
            when(accountRepository.save(any(Account.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
            AccountResponse expectedAccountResponse = mock(AccountResponse.class);
            when(accountMapper.toResponse(any(Account.class)))
                    .thenReturn(expectedAccountResponse);

            // Act
            AccountResponse actualResponse = accountService.createAccount(authentication);

            // Verify
            assertSame(expectedAccountResponse, actualResponse);

            verify(userRepository).findByEmail(email);
            verify(accountNumberGenerator).generate();
            verify(accountRepository).save(accountCaptor.capture());

            Account actualAccount = accountCaptor.getValue();
            assertEquals(email, actualAccount.getUser().getEmail());
            assertEquals(accountNumber, actualAccount.getAccountNumber());
            assertEquals(AccountStatus.ACTIVE, actualAccount.getStatus());
            assertEquals(BigDecimal.ZERO, actualAccount.getBalance());

            verify(auditService).record(
                    eq(AuditAction.ACCOUNT_CREATED),
                    eq(accountNumber),
                    eq(AuditStatus.SUCCESS),
                    eq("Account created successfully")
            );

            verify(accountMapper).toResponse(actualAccount);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.createAccount(null)
            );

            verifyNoInteractions(
                    userRepository,
                    accountNumberGenerator,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.createAccount(authentication)
            );

            verifyNoInteractions(
                    userRepository,
                    accountNumberGenerator,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.createAccount(anonymousAuthentication)
            );

            verifyNoInteractions(
                    userRepository,
                    accountNumberGenerator,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw UserNotFoundException when authenticated user is not found")
        void shouldThrowUserNotFoundExceptionWhenUserIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> accountService.createAccount(authentication)
            );

            verify(userRepository).findByEmail(email);

            verifyNoInteractions(
                    accountNumberGenerator,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }
    }

    @Nested
    @DisplayName("Get All Accounts Tests")
    class GetAllAccountsTests {

        private User user;
        private Authentication authentication;
        private String email;

        @BeforeEach
        void setup() {
            email = "john@gmail.com";

            user = new User(
                    "John Wick",
                    email,
                    "password-hash"
            );

            authentication = mock(Authentication.class);
        }

        @Test
        @DisplayName("Should get all accounts")
        void shouldGetAllAccounts() {
            when(authentication.isAuthenticated())
                    .thenReturn(true);
            when(authentication.getName())
                    .thenReturn(email);
            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            Account account1 = new Account(user, "1000001");
            Account account2 = new Account(user, "1000002");

            when(accountRepository.findAllByUser(user))
                    .thenReturn(List.of(account1, account2));

            AccountResponse response1 = mock(AccountResponse.class);
            AccountResponse response2 = mock(AccountResponse.class);


            when(accountMapper.toResponse(account1)).thenReturn(response1);
            when(accountMapper.toResponse(account2)).thenReturn(response2);

            // Act
            List<AccountResponse> actualResponses =
                    accountService.getAllAccounts(authentication);

            // Assert
            assertEquals(2, actualResponses.size());
            assertSame(response1, actualResponses.get(0));
            assertSame(response2, actualResponses.get(1));

            verify(accountRepository).findAllByUser(user);
            verify(accountMapper).toResponse(account1);
            verify(accountMapper).toResponse(account2);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.getAllAccounts(null)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.getAllAccounts(authentication)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.getAllAccounts(anonymousAuthentication)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw UserNotFoundException when user is not found")
        void shouldThrowUserNotFoundExceptionWhenUserIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> accountService.getAllAccounts(authentication)
            );

            verify(userRepository).findByEmail(email);

            verifyNoInteractions(
                    accountRepository,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should return empty list when user has no accounts")
        void shouldReturnEmptyListWhenUserHasNoAccounts() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findAllByUser(user))
                    .thenReturn(List.of());

            List<AccountResponse> actualResponses =
                    accountService.getAllAccounts(authentication);

            assertNotNull(actualResponses);
            assertTrue(actualResponses.isEmpty());

            verify(accountRepository).findAllByUser(user);
            verifyNoInteractions(accountMapper);
        }
    }

    @Nested
    @DisplayName("Get By Account Number Tests")
    class GetByAccountNumberTests {

        private User user;
        private Account account;
        private Authentication authentication;
        private String email;
        private String accountNumber;

        @BeforeEach
        void setup() {
            email = "john@gmail.com";
            accountNumber = "1000001";

            user = new User(
                    "John Wick",
                    email,
                    "password-hash"
            );

            account = new Account(user, accountNumber);

            authentication = mock(Authentication.class);
        }

        @Test
        @DisplayName("Should return account response when account is found")
        void shouldReturnAccountResponseWhenAccountIsFound() {

            // Arrange
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUser(accountNumber, user))
                    .thenReturn(Optional.of(account));

            AccountResponse expectedResponse = mock(AccountResponse.class);

            when(accountMapper.toResponse(account))
                    .thenReturn(expectedResponse);

            // Act
            AccountResponse actualResponse =
                    accountService.getByAccountNumber(authentication, accountNumber);

            // Assert
            assertSame(expectedResponse, actualResponse);

            verify(userRepository).findByEmail(email);
            verify(accountRepository).findByAccountNumberAndUser(accountNumber, user);
            verify(accountMapper).toResponse(account);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.getByAccountNumber(null, accountNumber)
            );

            verifyNoInteractions(userRepository, accountRepository, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.getByAccountNumber(authentication, accountNumber)
            );

            verifyNoInteractions(userRepository, accountRepository, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.getByAccountNumber(
                            anonymousAuthentication,
                            accountNumber
                    )
            );

            verifyNoInteractions(userRepository, accountRepository, accountMapper);
        }

        @Test
        @DisplayName("Should throw UserNotFoundException when user is not found")
        void shouldThrowUserNotFoundExceptionWhenUserIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> accountService.getByAccountNumber(authentication, accountNumber)
            );

            verify(userRepository).findByEmail(email);

            verifyNoInteractions(accountRepository, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when account is not found")
        void shouldThrowAccountNotFoundExceptionWhenAccountIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUser(accountNumber, user))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> accountService.getByAccountNumber(authentication, accountNumber)
            );

            verify(userRepository).findByEmail(email);
            verify(accountRepository).findByAccountNumberAndUser(accountNumber, user);

            verifyNoInteractions(accountMapper);
        }
    }

    @Nested
    @DisplayName("Close Account Tests")
    class CloseAccountTests {

        private User user;
        private Account account;
        private Authentication authentication;
        private String email;
        private String accountNumber;

        @BeforeEach
        void setup() {
            email = "john@gmail.com";
            accountNumber = "1000001";

            user = new User(
                    "John Wick",
                    email,
                    "password-hash"
            );

            account = new Account(user, accountNumber);

            authentication = mock(Authentication.class);
        }

        @Test
        @DisplayName("Should close account successfully")
        void shouldCloseAccountSuccessfully() {

            // Arrange
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUser(accountNumber, user))
                    .thenReturn(Optional.of(account));

            AccountResponse expectedResponse = mock(AccountResponse.class);

            when(accountMapper.toResponse(account))
                    .thenReturn(expectedResponse);

            // Act
            AccountResponse actualResponse =
                    accountService.closeAccount(authentication, accountNumber);

            // Assert
            assertSame(expectedResponse, actualResponse);
            assertEquals(AccountStatus.CLOSED, account.getStatus());

            verify(userRepository).findByEmail(email);
            verify(accountRepository).findByAccountNumberAndUser(accountNumber, user);

            verify(auditService).record(
                    eq(AuditAction.ACCOUNT_CLOSED),
                    eq(accountNumber),
                    eq(AuditStatus.SUCCESS),
                    eq("Account closed successfully")
            );

            verify(accountMapper).toResponse(account);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.closeAccount(null, accountNumber)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.closeAccount(authentication, accountNumber)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.closeAccount(
                            anonymousAuthentication,
                            accountNumber
                    )
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw UserNotFoundException when user is not found")
        void shouldThrowUserNotFoundExceptionWhenUserIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> accountService.closeAccount(authentication, accountNumber)
            );

            verify(userRepository).findByEmail(email);

            verifyNoInteractions(
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when account is not found")
        void shouldThrowAccountNotFoundExceptionWhenAccountIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUser(accountNumber, user))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> accountService.closeAccount(authentication, accountNumber)
            );

            verify(userRepository).findByEmail(email);
            verify(accountRepository).findByAccountNumberAndUser(accountNumber, user);

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is already closed")
        void shouldThrowAccountStateExceptionWhenAccountIsAlreadyClosed() {

            account.close();

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUser(accountNumber, user))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.closeAccount(authentication, accountNumber)
            );

            assertEquals(AccountStatus.CLOSED, account.getStatus());

            verify(auditService, never())
                    .record(any(), anyString(), any(), anyString());

            verify(accountMapper, never())
                    .toResponse(any(Account.class));
        }
    }

    @Nested
    @DisplayName("Activate Account Tests")
    class ActivateAccountTests {

        private Account account;
        private Authentication authentication;
        private String accountNumber;

        @BeforeEach
        void setup() {
            accountNumber = "1000001";

            User user = new User(
                    "John Wick",
                    "john@gmail.com",
                    "password-hash"
            );

            account = new Account(user, accountNumber);

            // Start with BLOCKED status for successful activation.
            account.block();

            authentication = mock(Authentication.class);
        }

        @Test
        @DisplayName("Should activate account successfully")
        void shouldActivateAccountSuccessfully() {

            // Arrange
            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.of(account));

            AccountResponse expectedResponse = mock(AccountResponse.class);

            when(accountMapper.toResponse(account))
                    .thenReturn(expectedResponse);

            // Act
            AccountResponse actualResponse =
                    accountService.activateAccount(authentication, accountNumber);

            // Assert
            assertSame(expectedResponse, actualResponse);
            assertEquals(AccountStatus.ACTIVE, account.getStatus());

            verify(accountRepository).findByAccountNumber(accountNumber);

            verify(auditService).record(
                    eq(AuditAction.ACCOUNT_ACTIVATED),
                    eq(accountNumber),
                    eq(AuditStatus.SUCCESS),
                    eq("Account activated successfully")
            );

            verify(accountMapper).toResponse(account);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.activateAccount(null, accountNumber)
            );

            verifyNoInteractions(accountRepository, auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.activateAccount(authentication, accountNumber)
            );

            verifyNoInteractions(accountRepository, auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.activateAccount(
                            anonymousAuthentication,
                            accountNumber
                    )
            );

            verifyNoInteractions(accountRepository, auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when account is not found")
        void shouldThrowAccountNotFoundExceptionWhenAccountIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> accountService.activateAccount(authentication, accountNumber)
            );

            verify(accountRepository).findByAccountNumber(accountNumber);

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is already closed")
        void shouldThrowAccountStateExceptionWhenAccountIsClosed() {

            account.close();

            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.activateAccount(authentication, accountNumber)
            );

            assertEquals(AccountStatus.CLOSED, account.getStatus());

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is already active")
        void shouldThrowAccountStateExceptionWhenAccountIsAlreadyActive() {

            account.activate();

            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.activateAccount(authentication, accountNumber)
            );

            assertEquals(AccountStatus.ACTIVE, account.getStatus());

            verifyNoInteractions(auditService, accountMapper);

        }
    }

    @Nested
    @DisplayName("Block Account Tests")
    class BlockAccountTests {

        private Account account;
        private Authentication authentication;
        private String accountNumber;

        @BeforeEach
        void setup() {
            accountNumber = "1000001";

            User user = new User(
                    "John Wick",
                    "john@gmail.com",
                    "password-hash"
            );

            account = new Account(user, accountNumber);

            authentication = mock(Authentication.class);
        }

        @Test
        @DisplayName("Should block account successfully")
        void shouldBlockAccountSuccessfully() {

            // Arrange
            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.of(account));

            AccountResponse expectedResponse = mock(AccountResponse.class);

            when(accountMapper.toResponse(account))
                    .thenReturn(expectedResponse);

            // Act
            AccountResponse actualResponse =
                    accountService.blockAccount(authentication, accountNumber);

            // Assert
            assertSame(expectedResponse, actualResponse);
            assertEquals(AccountStatus.BLOCKED, account.getStatus());

            verify(accountRepository).findByAccountNumber(accountNumber);

            verify(auditService).record(
                    eq(AuditAction.ACCOUNT_BLOCKED),
                    eq(accountNumber),
                    eq(AuditStatus.SUCCESS),
                    eq("Account blocked successfully")
            );

            verify(accountMapper).toResponse(account);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.blockAccount(null, accountNumber)
            );

            verifyNoInteractions(accountRepository, auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.blockAccount(authentication, accountNumber)
            );

            verifyNoInteractions(accountRepository, auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.blockAccount(
                            anonymousAuthentication,
                            accountNumber
                    )
            );

            verifyNoInteractions(accountRepository, auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when account is not found")
        void shouldThrowAccountNotFoundExceptionWhenAccountIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> accountService.blockAccount(authentication, accountNumber)
            );

            verify(accountRepository).findByAccountNumber(accountNumber);

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is already closed")
        void shouldThrowAccountStateExceptionWhenAccountIsClosed() {

            account.close();

            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.blockAccount(authentication, accountNumber)
            );

            assertEquals(AccountStatus.CLOSED, account.getStatus());

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is already blocked")
        void shouldThrowAccountStateExceptionWhenAccountIsAlreadyBlocked() {

            account.block();

            when(authentication.isAuthenticated()).thenReturn(true);

            when(accountRepository.findByAccountNumber(accountNumber))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.blockAccount(authentication, accountNumber)
            );

            assertEquals(AccountStatus.BLOCKED, account.getStatus());

            verifyNoInteractions(auditService, accountMapper);
        }
    }

    @Nested
    @DisplayName("Deposit Tests")
    class DepositTests {

        private Account account;
        private String accountNumber;
        private DepositRequest request;
        private BigDecimal amount;

        @BeforeEach
        void setup() {
            accountNumber = "1000001";

            User user = new User(
                    "John Wick",
                    "john@gmail.com",
                    "password-hash"
            );

            account = new Account(user, accountNumber);

            amount = new BigDecimal("1000");
            request = new DepositRequest(amount);
        }

        @Test
        @DisplayName("Should deposit amount successfully")
        void shouldDepositAmountSuccessfully() {

            // Arrange
            when(accountRepository.findByAccountNumberForUpdate(accountNumber))
                    .thenReturn(Optional.of(account));

            AccountResponse expectedResponse = mock(AccountResponse.class);

            when(accountMapper.toResponse(account))
                    .thenReturn(expectedResponse);

            // Act
            AccountResponse actualResponse =
                    accountService.deposit(accountNumber, request);

            // Assert
            assertSame(expectedResponse, actualResponse);
            assertEquals(amount, account.getBalance());

            verify(accountRepository).findByAccountNumberForUpdate(accountNumber);

            verify(auditService).record(
                    eq(AuditAction.DEPOSIT),
                    eq(accountNumber),
                    eq(AuditStatus.SUCCESS),
                    eq("Deposit completed successfully")
            );

            verify(accountMapper).toResponse(account);
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when account is not found")
        void shouldThrowAccountNotFoundExceptionWhenAccountIsNotFound() {

            when(accountRepository.findByAccountNumberForUpdate(accountNumber))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> accountService.deposit(accountNumber, request)
            );

            verify(accountRepository).findByAccountNumberForUpdate(accountNumber);
            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is inactive")
        void shouldThrowAccountStateExceptionWhenAccountIsInactive() {

            account.block();

            when(accountRepository.findByAccountNumberForUpdate(accountNumber))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.deposit(accountNumber, request)
            );

            assertEquals(AccountStatus.BLOCKED, account.getStatus());
            assertEquals(BigDecimal.ZERO, account.getBalance());

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw InvalidTransactionAmountException when deposit amount is invalid")
        void shouldThrowInvalidTransactionAmountExceptionWhenDepositAmountIsInvalid() {

            DepositRequest invalidRequest =
                    new DepositRequest(BigDecimal.ZERO);

            when(accountRepository.findByAccountNumberForUpdate(accountNumber))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    InvalidTransactionAmountException.class,
                    () -> accountService.deposit(accountNumber, invalidRequest)
            );

            assertEquals(BigDecimal.ZERO, account.getBalance());

            verifyNoInteractions(auditService, accountMapper);
        }
    }

    @Nested
    @DisplayName("Withdraw Tests")
    class WithdrawTests {

        private User user;
        private Account account;
        private Authentication authentication;
        private String email;
        private String accountNumber;
        private BigDecimal amount;
        private WithdrawRequest request;

        @BeforeEach
        void setup() {
            email = "john@gmail.com";
            accountNumber = "1000001";
            amount = new BigDecimal("500");

            user = new User(
                    "John Wick",
                    email,
                    "password-hash"
            );

            account = new Account(user, accountNumber);

            // Give the account sufficient balance.
            account.deposit(new BigDecimal("2000"));

            request = new WithdrawRequest(amount);

            authentication = mock(Authentication.class);
        }

        @Test
        @DisplayName("Should withdraw amount successfully")
        void shouldWithdrawAmountSuccessfully() {

            // Arrange
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUserForUpdate(
                    accountNumber, user))
                    .thenReturn(Optional.of(account));

            AccountResponse expectedResponse = mock(AccountResponse.class);

            when(accountMapper.toResponse(account))
                    .thenReturn(expectedResponse);

            // Act
            AccountResponse actualResponse =
                    accountService.withdraw(authentication, accountNumber, request);

            // Assert
            assertSame(expectedResponse, actualResponse);
            assertEquals(new BigDecimal("1500"), account.getBalance());

            verify(userRepository).findByEmail(email);

            verify(accountRepository)
                    .findByAccountNumberAndUserForUpdate(accountNumber, user);

            verify(auditService).record(
                    eq(AuditAction.WITHDRAWAL),
                    eq(accountNumber),
                    eq(AuditStatus.SUCCESS),
                    eq("Withdrawal completed successfully")
            );

            verify(accountMapper).toResponse(account);
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when authentication is null")
        void shouldThrowAccessDeniedExceptionWhenAuthenticationIsNull() {

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.withdraw(null, accountNumber, request)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when user is not authenticated")
        void shouldThrowAccessDeniedExceptionWhenUserIsNotAuthenticated() {

            when(authentication.isAuthenticated()).thenReturn(false);

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.withdraw(authentication, accountNumber, request)
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccessDeniedException for anonymous authentication")
        void shouldThrowAccessDeniedExceptionForAnonymousAuthentication() {

            Authentication anonymousAuthentication = new AnonymousAuthenticationToken(
                    "test-key",
                    "anonymousUser",
                    AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")
            );

            assertThrows(
                    AccessDeniedException.class,
                    () -> accountService.withdraw(
                            anonymousAuthentication,
                            accountNumber,
                            request
                    )
            );

            verifyNoInteractions(
                    userRepository,
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw UserNotFoundException when user is not found")
        void shouldThrowUserNotFoundExceptionWhenUserIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.empty());

            assertThrows(
                    UserNotFoundException.class,
                    () -> accountService.withdraw(authentication, accountNumber, request)
            );

            verify(userRepository).findByEmail(email);

            verifyNoInteractions(
                    accountRepository,
                    auditService,
                    accountMapper
            );
        }

        @Test
        @DisplayName("Should throw AccountNotFoundException when account is not found")
        void shouldThrowAccountNotFoundExceptionWhenAccountIsNotFound() {

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUserForUpdate(
                    accountNumber, user))
                    .thenReturn(Optional.empty());

            assertThrows(
                    AccountNotFoundException.class,
                    () -> accountService.withdraw(authentication, accountNumber, request)
            );

            verify(userRepository).findByEmail(email);

            verify(accountRepository)
                    .findByAccountNumberAndUserForUpdate(accountNumber, user);

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw AccountStateException when account is inactive")
        void shouldThrowAccountStateExceptionWhenAccountIsInactive() {

            account.block();

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUserForUpdate(
                    accountNumber, user))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    AccountStateException.class,
                    () -> accountService.withdraw(authentication, accountNumber, request)
            );

            assertEquals(new BigDecimal("2000"), account.getBalance());

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw InsufficientBalanceException when balance is insufficient")
        void shouldThrowInsufficientBalanceExceptionWhenBalanceIsInsufficient() {

            WithdrawRequest largeWithdrawal =
                    new WithdrawRequest(new BigDecimal("3000"));

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUserForUpdate(
                    accountNumber, user))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    InsufficientAvailableBalanceException.class,
                    () -> accountService.withdraw(
                            authentication,
                            accountNumber,
                            largeWithdrawal
                    )
            );

            assertEquals(new BigDecimal("2000"), account.getBalance());

            verifyNoInteractions(auditService, accountMapper);
        }

        @Test
        @DisplayName("Should throw InvalidTransactionAmountException when withdrawal amount is invalid")
        void shouldThrowInvalidTransactionAmountExceptionWhenWithdrawalAmountIsInvalid() {

            WithdrawRequest invalidRequest =
                    new WithdrawRequest(BigDecimal.ZERO);

            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn(email);

            when(userRepository.findByEmail(email))
                    .thenReturn(Optional.of(user));

            when(accountRepository.findByAccountNumberAndUserForUpdate(
                    accountNumber, user))
                    .thenReturn(Optional.of(account));

            assertThrows(
                    InvalidTransactionAmountException.class,
                    () -> accountService.withdraw(
                            authentication,
                            accountNumber,
                            invalidRequest
                    )
            );

            assertEquals(new BigDecimal("2000"), account.getBalance());

            verifyNoInteractions(auditService, accountMapper);
        }
    }
}

