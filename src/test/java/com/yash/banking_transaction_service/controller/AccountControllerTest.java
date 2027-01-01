package com.yash.banking_transaction_service.controller;

import com.yash.banking_transaction_service.dto.AccountResponse;
import com.yash.banking_transaction_service.dto.DepositRequest;
import com.yash.banking_transaction_service.dto.WithdrawRequest;
import com.yash.banking_transaction_service.enums.AccountStatus;
import com.yash.banking_transaction_service.exceptions.account.AccountNotFoundException;
import com.yash.banking_transaction_service.exceptions.account.AccountStateException;
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.service.AccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountController.class)
@AutoConfigureMockMvc(addFilters = false)
public class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @Nested
    @DisplayName("Create Account Tests")
    class CreateAccountTests {

        @Test
        @DisplayName("Should create account")
        void shouldCreateAccount() throws Exception {
            AccountResponse expectedResponse = new AccountResponse(
                    "1000001",
                    BigDecimal.ZERO,
                    Instant.now(),
                    AccountStatus.ACTIVE
            );
            Authentication authentication = mock(Authentication.class);
            when(accountService.createAccount(authentication))
                    .thenReturn(expectedResponse);

            mockMvc.perform(post("/api/accounts").principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value("1000001"))
                    .andExpect(jsonPath("$.balance").value(BigDecimal.ZERO))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            verify(accountService, times(1))
                    .createAccount(authentication);
        }

        @Test
        @DisplayName("Should return conflict when user is not found")
        void shouldReturnConflictWhenUserIsNotFound() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.createAccount(authentication))
                    .thenThrow(new UserNotFoundException());

            mockMvc.perform(post("/api/accounts")
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService, times(1))
                    .createAccount(authentication);
        }
    }

    @Nested
    @DisplayName("Get Account By Number Tests")
    class GetAccountByNumberTests {
        private final String accountNumber = "1000001";

        @Test
        @DisplayName("Get by account number")
        void shouldGetByAccountNumber() throws Exception {
            Authentication authentication = mock(Authentication.class);
            AccountResponse expectedResponse = new AccountResponse(
                    accountNumber,
                    new BigDecimal("1000"),
                    Instant.now(),
                    AccountStatus.ACTIVE
            );
            when(accountService.getByAccountNumber(authentication, expectedResponse.accountNumber()))
                    .thenReturn(expectedResponse);

            mockMvc.perform(get("/api/accounts/{accountNumber}", accountNumber).principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                    .andExpect(jsonPath("$.balance").value(1000));

            verify(accountService).getByAccountNumber(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return not found when account does not exist")
        void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.getByAccountNumber(authentication, accountNumber))
                    .thenThrow(new AccountNotFoundException(accountNumber));

            mockMvc.perform(get("/api/accounts/{accountNumber}", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isNotFound());

            verify(accountService)
                    .getByAccountNumber(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return conflict when user is not found")
        void shouldReturnConflictWhenUserIsNotFound() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.getByAccountNumber(authentication, accountNumber))
                    .thenThrow(new UserNotFoundException());

            mockMvc.perform(get("/api/accounts/{accountNumber}", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("User not found"));

            verify(accountService, times(1))
                    .getByAccountNumber(authentication, accountNumber);
        }
    }

    @Nested
    @DisplayName("Get All Accounts Tests")
    class GetAllAccountsTests {

        @Test
        @DisplayName("Should get all accounts")
        void shouldGetAllAccounts() throws Exception {

            Authentication authentication = mock(Authentication.class);

            List<AccountResponse> expectedResponses = List.of(
                    new AccountResponse(
                            "1000001",
                            new BigDecimal("1000.00"),
                            Instant.parse("2026-12-01T10:00:00Z"),
                            AccountStatus.ACTIVE
                    ),
                    new AccountResponse(
                            "1000002",
                            new BigDecimal("2500.00"),
                            Instant.parse("2026-12-02T10:00:00Z"),
                            AccountStatus.ACTIVE
                    )
            );

            when(accountService.getAllAccounts(authentication))
                    .thenReturn(expectedResponses);

            mockMvc.perform(get("/api/accounts")
                            .principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].accountNumber").value("1000001"))
                    .andExpect(jsonPath("$[0].balance").value(1000.00))
                    .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                    .andExpect(jsonPath("$[1].accountNumber").value("1000002"))
                    .andExpect(jsonPath("$[1].balance").value(2500.00))
                    .andExpect(jsonPath("$[1].status").value("ACTIVE"));

            verify(accountService, times(1))
                    .getAllAccounts(authentication);
        }

        @Test
        @DisplayName("Should return empty list when user has no accounts")
        void shouldReturnEmptyListWhenUserHasNoAccounts() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.getAllAccounts(authentication))
                    .thenReturn(List.of());

            mockMvc.perform(get("/api/accounts")
                            .principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(content().json("[]"));

            verify(accountService, times(1))
                    .getAllAccounts(authentication);
        }

        @Test
        @DisplayName("Should return conflict when authenticated user is not found")
        void shouldReturnConflictWhenAuthenticatedUserIsNotFound() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.getAllAccounts(authentication))
                    .thenThrow(new UserNotFoundException());

            mockMvc.perform(get("/api/accounts")
                            .principal(authentication))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("User not found"));

            verify(accountService, times(1))
                    .getAllAccounts(authentication);
        }
    }

    @Nested
    @DisplayName("Withdraw Tests")
    class WithDrawTests {
        private String accountNumber = "1000001";

        @Test
        @DisplayName("Should withraw successfully")
        void shouldWithdraw() throws Exception {
            Authentication authentication = mock(Authentication.class);
            AccountResponse expectedResponse = new AccountResponse(
                    accountNumber,
                    new BigDecimal("1000"),
                    Instant.now(),
                    AccountStatus.ACTIVE
            );
            when(accountService.withdraw(eq(authentication), eq(accountNumber), any(WithdrawRequest.class)))
                    .thenReturn(expectedResponse);

            mockMvc.perform(post("/api/accounts/{accountNumber}/withdraw", accountNumber)
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON_VALUE)
                            .content(
                                    """
                                            {
                                                "amount" : 500
                                            }
                                            """
                            ))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                    .andExpect(jsonPath("$.balance").value(1000))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            verify(accountService).withdraw(eq(authentication),eq(accountNumber),any(WithdrawRequest.class));
        }

        @Test
        @DisplayName("Should return 404 when account does not exist")
        void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {
            Authentication authentication = mock(Authentication.class);

            when(accountService.withdraw(
                    eq(authentication),
                    eq(accountNumber),
                    any(WithdrawRequest.class)
            )).thenThrow(new AccountNotFoundException(accountNumber));

            mockMvc.perform(post("/api/accounts/{accountNumber}/withdraw", accountNumber)
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {"amount": 500}
                            """))
                    .andExpect(status().isNotFound());

            verify(accountService).withdraw(
                    eq(authentication), eq(accountNumber), any(WithdrawRequest.class)
            );
        }

        @Test
        @DisplayName("Should return 409 when user does not exist")
        void shouldReturnConflictWhenUserDoesNotExist() throws Exception {
            Authentication authentication = mock(Authentication.class);

            when(accountService.withdraw(
                    eq(authentication),
                    eq(accountNumber),
                    any(WithdrawRequest.class)
            )).thenThrow(new UserNotFoundException());

            mockMvc.perform(post("/api/accounts/{accountNumber}/withdraw", accountNumber)
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {"amount": 500}
                            """))
                    .andExpect(status().isConflict());

            verify(accountService).withdraw(
                    eq(authentication), eq(accountNumber), any(WithdrawRequest.class)
            );
        }

        @Test
        @DisplayName("Should return 409 when account is not active")
        void shouldReturnConflictWhenAccountIsNotActive() throws Exception {
            Authentication authentication = mock(Authentication.class);

            when(accountService.withdraw(
                    eq(authentication),
                    eq(accountNumber),
                    any(WithdrawRequest.class)
            )).thenThrow(new AccountStateException(
                    "Only active accounts can process withdrawals"
            ));

            mockMvc.perform(post("/api/accounts/{accountNumber}/withdraw", accountNumber)
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {"amount": 500}
                            """))
                    .andExpect(status().isConflict());

            verify(accountService).withdraw(
                    eq(authentication), eq(accountNumber), any(WithdrawRequest.class)
            );
        }

        @Test
        @DisplayName("Should reject zero withdrawal amount")
        void shouldRejectZeroWithdrawalAmount() throws Exception {
            Authentication authentication = mock(Authentication.class);

            mockMvc.perform(post("/api/accounts/{accountNumber}/withdraw", accountNumber)
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {"amount": 0}
                            """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(accountService);
        }

        @Test
        @DisplayName("Should reject negative withdrawal amount")
        void shouldRejectNegativeWithdrawalAmount() throws Exception {
            Authentication authentication = mock(Authentication.class);

            mockMvc.perform(post("/api/accounts/{accountNumber}/withdraw", accountNumber)
                            .principal(authentication)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {"amount": -100}
                            """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(accountService);
        }
    }

    @Nested
    @DisplayName("Deposit Tests")
    class DepositTests {

        private final String accountNumber = "1000001";

        @Test
        @DisplayName("Should deposit money")
        void shouldDepositMoney() throws Exception {

            AccountResponse response = new AccountResponse(
                    accountNumber,
                    new BigDecimal("1500.00"),
                    Instant.parse("2026-12-01T10:00:00Z"),
                    AccountStatus.ACTIVE
            );

            when(accountService.deposit(eq(accountNumber), any(DepositRequest.class)))
                    .thenReturn(response);

            mockMvc.perform(post("/api/accounts/{accountNumber}/deposit", accountNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "amount": 500.00
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                    .andExpect(jsonPath("$.balance").value(1500))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            verify(accountService, times(1))
                    .deposit(eq(accountNumber), any(DepositRequest.class));
        }

        @Test
        @DisplayName("Should return bad request for zero deposit amount")
        void shouldReturnBadRequestForZeroDepositAmount() throws Exception {

            mockMvc.perform(post("/api/accounts/{accountNumber}/deposit", accountNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "amount": 0
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(accountService);
        }

        @Test
        @DisplayName("Should return bad request for negative deposit amount")
        void shouldReturnBadRequestForNegativeDepositAmount() throws Exception {

            mockMvc.perform(post("/api/accounts/{accountNumber}/deposit", accountNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "amount": -100
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(accountService);
        }

        @Test
        @DisplayName("Should return not found when account does not exist")
        void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {
            when(accountService.deposit(eq(accountNumber), any(DepositRequest.class)))
                    .thenThrow(new AccountNotFoundException(accountNumber));

            mockMvc.perform(post("/api/accounts/{accountNumber}/deposit", accountNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "amount": 500
                                    }
                                    """))
                    .andExpect(status().isNotFound());

            verify(accountService, times(1))
                    .deposit(eq(accountNumber), any(DepositRequest.class));
        }

        @Test
        @DisplayName("Should return conflict when account is not active")
        void shouldReturnConflictWhenAccountIsNotActive() throws Exception {
            when(accountService.deposit(eq(accountNumber), any(DepositRequest.class)))
                    .thenThrow(new AccountStateException(
                            "Only active accounts can receive deposits"
                    ));

            mockMvc.perform(post("/api/accounts/{accountNumber}/deposit", accountNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "amount": 500
                                    }
                                    """))
                    .andExpect(status().isConflict());

            verify(accountService)
                    .deposit(eq(accountNumber), any(DepositRequest.class));
        }
    }

    @Nested
    @DisplayName("Close Account Tests")
    class CloseAccountTests {

        private final String accountNumber = "1000001";

        @Test
        @DisplayName("Should close account successfully")
        void shouldCloseAccount() throws Exception {

            Authentication authentication = mock(Authentication.class);

            AccountResponse expectedResponse = new AccountResponse(
                    accountNumber,
                    new BigDecimal("1000.00"),
                    Instant.parse("2026-12-01T10:00:00Z"),
                    AccountStatus.CLOSED
            );

            when(accountService.closeAccount(authentication, accountNumber))
                    .thenReturn(expectedResponse);

            mockMvc.perform(patch("/api/accounts/{accountNumber}/close", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                    .andExpect(jsonPath("$.balance").value(1000))
                    .andExpect(jsonPath("$.status").value("CLOSED"));

            verify(accountService).closeAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return not found when account does not exist")
        void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.closeAccount(authentication, accountNumber))
                    .thenThrow(new AccountNotFoundException(accountNumber));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/close", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isNotFound());

            verify(accountService).closeAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return conflict when user is not found")
        void shouldReturnConflictWhenUserIsNotFound() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.closeAccount(authentication, accountNumber))
                    .thenThrow(new UserNotFoundException());

            mockMvc.perform(patch("/api/accounts/{accountNumber}/close", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService).closeAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return conflict when account is already closed")
        void shouldReturnConflictWhenAccountIsAlreadyClosed() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.closeAccount(authentication, accountNumber))
                    .thenThrow(new AccountStateException("Account is already closed"));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/close", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService).closeAccount(authentication, accountNumber);
        }
    }

    @Nested
    @DisplayName("Activate Account Tests")
    class ActivateAccountTests {

        private final String accountNumber = "1000001";

        @Test
        @DisplayName("Should activate account successfully")
        void shouldActivateAccount() throws Exception {

            Authentication authentication = mock(Authentication.class);

            AccountResponse expectedResponse = new AccountResponse(
                    accountNumber,
                    new BigDecimal("1000.00"),
                    Instant.parse("2026-12-01T10:00:00Z"),
                    AccountStatus.ACTIVE
            );

            when(accountService.activateAccount(authentication, accountNumber))
                    .thenReturn(expectedResponse);

            mockMvc.perform(patch("/api/accounts/{accountNumber}/activate", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                    .andExpect(jsonPath("$.balance").value(1000))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            verify(accountService).activateAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return not found when account does not exist")
        void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.activateAccount(authentication, accountNumber))
                    .thenThrow(new AccountNotFoundException(accountNumber));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/activate", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isNotFound());

            verify(accountService).activateAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return conflict when closed account is activated")
        void shouldReturnConflictWhenClosedAccountIsActivated() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.activateAccount(authentication, accountNumber))
                    .thenThrow(new AccountStateException(
                            "Closed account cannot be activated"
                    ));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/activate", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService).activateAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return conflict when account is already active")
        void shouldReturnConflictWhenAccountIsAlreadyActive() throws Exception {

            Authentication authentication = mock(Authentication.class);

            when(accountService.activateAccount(authentication, accountNumber))
                    .thenThrow(new AccountStateException(
                            "Account is already active"
                    ));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/activate", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService).activateAccount(authentication, accountNumber);
        }
    }

    @Nested
    @DisplayName("Block Account Tests")
    class BlockAccountTests {

        private final String accountNumber = "1000001";

        @Test
        @DisplayName("Should block account successfully")
        void shouldBlockAccountSuccessfully() throws Exception {
            Authentication authentication = mock(Authentication.class);

            AccountResponse expectedResponse = new AccountResponse(
                    accountNumber,
                    new BigDecimal("1000.00"),
                    Instant.parse("2026-01-01T10:00:00Z"),
                    AccountStatus.BLOCKED
            );

            when(accountService.blockAccount(authentication, accountNumber))
                    .thenReturn(expectedResponse);

            mockMvc.perform(patch("/api/accounts/{accountNumber}/block", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                    .andExpect(jsonPath("$.balance").value(1000.00))
                    .andExpect(jsonPath("$.status").value("BLOCKED"));

            verify(accountService).blockAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return 404 when account does not exist")
        void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {
            Authentication authentication = mock(Authentication.class);

            when(accountService.blockAccount(authentication, accountNumber))
                    .thenThrow(new AccountNotFoundException(accountNumber));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/block", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isNotFound());

            verify(accountService).blockAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return 409 when account is already blocked")
        void shouldReturnConflictWhenAccountAlreadyBlocked() throws Exception {
            Authentication authentication = mock(Authentication.class);

            when(accountService.blockAccount(authentication, accountNumber))
                    .thenThrow(new AccountStateException("Account is already blocked"));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/block", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService).blockAccount(authentication, accountNumber);
        }

        @Test
        @DisplayName("Should return 409 when account is closed")
        void shouldReturnConflictWhenAccountIsClosed() throws Exception {
            Authentication authentication = mock(Authentication.class);

            when(accountService.blockAccount(authentication, accountNumber))
                    .thenThrow(new AccountStateException("Closed account cannot be blocked "));

            mockMvc.perform(patch("/api/accounts/{accountNumber}/block", accountNumber)
                            .principal(authentication))
                    .andExpect(status().isConflict());

            verify(accountService).blockAccount(authentication, accountNumber);
        }
    }

}
