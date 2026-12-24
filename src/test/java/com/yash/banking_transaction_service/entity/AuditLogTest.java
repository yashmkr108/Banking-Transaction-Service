package com.yash.banking_transaction_service.entity;

import com.yash.banking_transaction_service.enums.AuditAction;
import com.yash.banking_transaction_service.enums.AuditStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuditLogTest {

    @Test
    void shouldCreateAuditLog() {
        AuditLog auditLog = new AuditLog(
                AuditAction.ACCOUNT_ACTIVATED,
                "TR-101",
                AuditStatus.SUCCESS,
                "Transfer completed"
        );

        assertEquals(AuditAction.ACCOUNT_ACTIVATED, auditLog.getAction());
        assertEquals("TR-101", auditLog.getReference());
        assertEquals(AuditStatus.SUCCESS, auditLog.getStatus());
        assertEquals("Transfer completed", auditLog.getMessage());
        assertNotNull(auditLog.getCreatedAt());
    }
}