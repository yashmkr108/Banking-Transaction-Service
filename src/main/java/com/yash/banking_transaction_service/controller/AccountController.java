package com.yash.banking_transaction_service.controller;

import com.yash.banking_transaction_service.dto.AccountResponse;
import com.yash.banking_transaction_service.dto.DepositRequest;
import com.yash.banking_transaction_service.dto.WithdrawRequest;
import com.yash.banking_transaction_service.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public AccountResponse createAccount(Authentication authentication) {
        return accountService.createAccount(authentication);
    }

    @GetMapping("/{accountNumber}")
    public AccountResponse getByAccountNumber(@PathVariable String accountNumber, Authentication authentication) {
        return accountService.getByAccountNumber(authentication, accountNumber);
    }

    @GetMapping
    public List<AccountResponse> getByAccountNumber(Authentication authentication) {
        return accountService.getAllAccounts(authentication);
    }

    @PostMapping("/{accountNumber}/withdraw")
    public AccountResponse withdraw(
            Authentication authentication,
            @PathVariable String accountNumber,
            @Valid @RequestBody WithdrawRequest request
    ) {
        return accountService.withdraw(authentication, accountNumber, request);
    }

    @PostMapping("/{accountNumber}/deposit")
    public AccountResponse deposit(@PathVariable String accountNumber, @Valid @RequestBody DepositRequest request) {
        return accountService.deposit(accountNumber, request);
    }

    @PatchMapping("/{accountNumber}/close")
    public AccountResponse closeAccount(@PathVariable String accountNumber, Authentication authentication) {
        return accountService.closeAccount(authentication, accountNumber);
    }

    @PatchMapping("/{accountNumber}/activate")
    public AccountResponse activateAccount(@PathVariable String accountNumber, Authentication authentication) {
        return accountService.activateAccount(authentication, accountNumber);
    }

    @PatchMapping("/{accountNumber}/block")
    public AccountResponse blockAccount(@PathVariable String accountNumber, Authentication authentication) {
        return accountService.blockAccount(authentication, accountNumber);
    }
}
