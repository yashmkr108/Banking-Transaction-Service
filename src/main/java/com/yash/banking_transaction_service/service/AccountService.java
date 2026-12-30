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
import com.yash.banking_transaction_service.exceptions.user.UserNotFoundException;
import com.yash.banking_transaction_service.generator.AccountNumberGenerator;
import com.yash.banking_transaction_service.mapper.AccountMapper;
import com.yash.banking_transaction_service.repository.AccountRepository;
import com.yash.banking_transaction_service.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final AccountMapper accountMapper;
    private final AccountNumberGenerator accountNumberGenerator;
    private final AuditService auditService;
    private final UserRepository userRepository;

    public AccountService(
            AccountRepository accountRepository,
            AccountMapper accountMapper,
            AccountNumberGenerator accountNumberGenerator,
            AuditService auditService,
            UserRepository userRepository
    ) {
        this.accountRepository = accountRepository;
        this.accountMapper = accountMapper;
        this.accountNumberGenerator = accountNumberGenerator;
        this.auditService = auditService;
        this.userRepository = userRepository;
    }

    @Transactional
    public AccountResponse createAccount(Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();
        User user = userRepository.findByEmail(email).orElseThrow(() -> new UserNotFoundException());

        String accountNumber = accountNumberGenerator.generate();

        Account account = new Account(user, accountNumber);
        Account savedAccount = accountRepository.save(account);

        auditService.record(
                AuditAction.ACCOUNT_CREATED,
                account.getAccountNumber(),
                AuditStatus.SUCCESS,
                "Account created successfully"
        );

        return accountMapper.toResponse(savedAccount);
    }

    public List<AccountResponse> getAllAccounts(Authentication authentication) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        return accountRepository.findAllByUser(user)
                .stream()
                .map(accountMapper::toResponse)
                .toList();
    }

    public AccountResponse getByAccountNumber(Authentication authentication, String accountNumber) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);


        Account account = accountRepository.findByAccountNumberAndUser(accountNumber, user)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
        return accountMapper.toResponse(account);
    }

    @Transactional
    public AccountResponse closeAccount(Authentication authentication, String accountNumber) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        Account account = accountRepository.findByAccountNumberAndUser(accountNumber, user)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new AccountStateException("Account is already closed");
        }

        account.close();

        auditService.record(
                AuditAction.ACCOUNT_CLOSED,
                account.getAccountNumber(),
                AuditStatus.SUCCESS,
                "Account closed successfully"
        );

        return accountMapper.toResponse(account);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AccountResponse activateAccount(Authentication authentication, String accountNumber) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }

        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new AccountStateException("Closed account cannot be activated");
        }

        if (account.getStatus() == AccountStatus.ACTIVE) {
            throw new AccountStateException("Account is already active");
        }

        account.activate();

        auditService.record(
                AuditAction.ACCOUNT_ACTIVATED,
                account.getAccountNumber(),
                AuditStatus.SUCCESS,
                "Account activated successfully"
        );

        return accountMapper.toResponse(account);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public AccountResponse blockAccount(Authentication authentication, String accountNumber) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new AccountStateException("Closed account cannot be blocked ");
        }

        if (account.getStatus() == AccountStatus.BLOCKED) {
            throw new AccountStateException("Account is already blocked");
        }

        account.block();

        auditService.record(
                AuditAction.ACCOUNT_BLOCKED,
                account.getAccountNumber(),
                AuditStatus.SUCCESS,
                "Account blocked successfully"
        );

        return accountMapper.toResponse(account);
    }


    @Transactional
    public AccountResponse deposit(String accountNumber, DepositRequest request) {
        Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountStateException("Only active accounts can receive deposits");
        }
        account.deposit(request.amount());
        auditService.record(
                AuditAction.DEPOSIT,
                account.getAccountNumber(),
                AuditStatus.SUCCESS,
                "Deposit completed successfully"
        );
        return accountMapper.toResponse(account);
    }

    @Transactional
    public AccountResponse withdraw(
            Authentication authentication,
            String accountNumber,
            WithdrawRequest request
    ) {
        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("User is not authenticated");
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(UserNotFoundException::new);

        Account account = accountRepository
                .findByAccountNumberAndUserForUpdate(accountNumber, user)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountStateException(
                    "Only active accounts can process withdrawals"
            );
        }

        account.withdraw(request.amount());

        auditService.record(
                AuditAction.WITHDRAWAL,
                account.getAccountNumber(),
                AuditStatus.SUCCESS,
                "Withdrawal completed successfully"
        );

        return accountMapper.toResponse(account);
    }
}
