
package com.yash.banking_transaction_service.service;

import com.yash.banking_transaction_service.entity.AuditLog;
import com.yash.banking_transaction_service.enums.AuditAction;
import com.yash.banking_transaction_service.enums.AuditStatus;
import com.yash.banking_transaction_service.repository.AuditLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditService auditService;

    private AuditAction action;
    private AuditStatus status;
    private String reference;
    private String message;

    @BeforeEach
    void setUp() {
        action = AuditAction.TRANSFER_CREATED;
        status = AuditStatus.SUCCESS;
        reference = "TRF-123";
        message = "Transfer created successfully";
    }

    @Test
    void shouldCreateAndSaveAuditLogSuccessfully() {

        auditService.record(action, reference, status, message);

        ArgumentCaptor<AuditLog> captor =
                ArgumentCaptor.forClass(AuditLog.class);

        verify(auditLogRepository).save(captor.capture());

        AuditLog savedLog = captor.getValue();

        assertEquals(action, savedLog.getAction());
        assertEquals(reference, savedLog.getReference());
        assertEquals(status, savedLog.getStatus());
        assertEquals(message, savedLog.getMessage());
    }

    @Test
    void shouldPropagateExceptionWhenRepositorySaveFails() {

        RuntimeException repositoryException =
                new RuntimeException("Database unavailable");

        when(auditLogRepository.save(any(AuditLog.class)))
                .thenThrow(repositoryException);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> auditService.record(
                        action,
                        reference,
                        status,
                        message
                )
        );

        assertSame(repositoryException, exception);

        verify(auditLogRepository).save(any(AuditLog.class));
    }
}

