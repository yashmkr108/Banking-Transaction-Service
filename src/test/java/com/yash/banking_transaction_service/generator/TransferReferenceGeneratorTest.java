package com.yash.banking_transaction_service.generator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

public class TransferReferenceGeneratorTest {

    private TransferReferenceGenerator generator;
    private String transferReference;

    @BeforeEach
    void setup() {
        generator = new TransferReferenceGenerator();
        transferReference = generator.generate();
    }

    @Test
    @DisplayName("Reference starts with TRF-")
    void ReferenceStartsWithTRF() {
        assertTrue(transferReference.startsWith("TRF-"));
    }

    @Test
    @DisplayName("Two generated references are differ")
    void twoGeneratedReferencesAreDifferent(){
        String transferReference2 = generator.generate();
        assertNotEquals(transferReference,transferReference2);
    }

    @Test
    @DisplayName("Reference contains today's date")
    void referenceContainsTodayDate(){
        String expectedDate = LocalDate.now().toString().replace("-","");
        String actualDate = transferReference.split("-")[1];

        assertEquals(expectedDate,actualDate);
    }

    @Test
    @DisplayName("should contain exactly 32 uppercase hexadecimal characters")
    void shouldContain32HexadecimalCharacter(){
        String randomPart = transferReference.split("-")[2];

        assertEquals(32, randomPart.length());
        assertTrue(randomPart.matches("[0-9A-F]{32}"));
    }
}
