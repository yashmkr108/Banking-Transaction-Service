package com.yash.banking_transaction_service.generator;

import com.yash.banking_transaction_service.dto.CreateTransferRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;

public class RequestFingerprintGeneratorTest {
    private CreateTransferRequest createTransferRequest;
    private String fingerprint;
    private RequestFingerprintGenerator generator;

    @BeforeEach
    void setup() {
        createTransferRequest = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000")
        );
        generator = new RequestFingerprintGenerator();
        fingerprint = generator.generate(createTransferRequest);
    }

    @Test
    @DisplayName("Same request produces the same fingerprint")
    void sameRequestProduceSameFingerprint() {
        String fingerprint2 = generator.generate(createTransferRequest);
        assertEquals(fingerprint, fingerprint2);
    }

    @Test
    @DisplayName("Different source account produces a different fingerprint")
    void differentSourceAccountProducesADifferentFingerprint() {
        CreateTransferRequest createTransferRequest2 = new CreateTransferRequest(
                "10000003",
                "10000002",
                new BigDecimal("1000")
        );
        String fingerprint2 = generator.generate(createTransferRequest2);
        assertNotEquals(fingerprint, fingerprint2);
    }

    @Test
    @DisplayName("Different destination account produces a different fingerprint")
    void differentDestinationAccountProducesADifferentFingerprint() {
        CreateTransferRequest createTransferRequest2 = new CreateTransferRequest(
                "10000001",
                "10000003",
                new BigDecimal("1000")
        );
        String fingerprint2 = generator.generate(createTransferRequest2);
        assertNotEquals(fingerprint, fingerprint2);
    }

    @Test
    @DisplayName("Different amount produces a different fingerprint")
    void differentAmountProducesADifferentFingerprint() {
        CreateTransferRequest createTransferRequest2 = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("100")
        );
        String fingerprint2 = generator.generate(createTransferRequest2);
        assertNotEquals(fingerprint, fingerprint2);
    }

    @Test
    @DisplayName("Amounts with more than two meaningful decimal places are rejected")
    void shouldThrowExceptionWhenAmountHaveMoreThan2DecimalPlaces() {
        CreateTransferRequest createTransferRequest2 = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("100.423")
        );

        assertThrows(
                ArithmeticException.class,
                () -> generator.generate(createTransferRequest2)
        );
    }

    @Test
    @DisplayName("Equivalent amounts with different scales produce the same fingerprint")
    void equivalentAmountsProduceSameFingerprint() {
        CreateTransferRequest request = new CreateTransferRequest(
                "10000001",
                "10000002",
                new BigDecimal("1000.00")
        );

        assertEquals(fingerprint, generator.generate(request));
    }

    @Test
    @DisplayName("Fingerprint should be a valid SHA-256 hexadecimal hash")
    void fingerprintShouldBeValidSha256Hash() {
        assertTrue(fingerprint.matches("[0-9a-f]{64}"));
    }
}
