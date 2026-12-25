package com.yash.banking_transaction_service.generator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class InstanceIdentityTest {
    private InstanceIdentity instance;
    private String workerId;

    @BeforeEach
    void setup(){
        instance = new InstanceIdentity();
        workerId = instance.getWorkerId();
    }

    @Test
    @DisplayName("workerId should not be null")
    void workerIdShouldNotBeNull(){
        assertNotNull(workerId);
    }

    @Test
    @DisplayName("workerId should not be empty")
    void workerIdShouldNotBeEmpty(){
        assertFalse(workerId.isEmpty());
    }

    @Test
    @DisplayName("Worker ID should be a valid UUID")
    void workerIdShouldBeValidUUID() {
        assertDoesNotThrow(() -> UUID.fromString(workerId));
    }

    @Test
    @DisplayName("Different instances should have different worker IDs")
    void differentInstancesShouldHaveDifferentWorkerIds() {
        InstanceIdentity instance2 = new InstanceIdentity();
        String workerId2 = instance2.getWorkerId();
        assertNotEquals(workerId, workerId2);
    }
}
