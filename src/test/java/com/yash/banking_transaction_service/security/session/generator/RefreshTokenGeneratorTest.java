package com.yash.banking_transaction_service.security.session.generator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

public class RefreshTokenGeneratorTest {
    private RefreshTokenGenerator generator;
    private String token;

    @BeforeEach
    void setup(){
        generator = new RefreshTokenGenerator();
        token = generator.generateToken();
    }

    // Generate token
    @Test
    @DisplayName("Generated token should not be null")
    void generatedTokenShouldNotBeNull(){
        assertNotNull(token);
    }

    @Test
    @DisplayName("Generated token should not be empty")
    void generatedTokenShouldNotBeEmpty(){
        assertFalse(token.isEmpty());
    }

    @Test
    @DisplayName("Two generated token should be different")
    void twoGeneratedTokensShouldBeDifferent(){
        String token2 = generator.generateToken();
        assertNotEquals(token2,token);
    }

    @Test
    @DisplayName("Generated token should decode to 32 bytes")
    void generatedTokenShouldDecodeTo32Bytes(){
        byte[] decode = Base64.getUrlDecoder().decode(token);
        assertEquals(32,decode.length);
    }

    // Hash token Test
    @Test
    @DisplayName("Same input should produce the same hash")
    void sameInputShouldProduceSameHash(){
        String hash1 = generator.hashToken(token);
        String hash2 = generator.hashToken(token);

        assertEquals(hash1,hash2);
    }

    @Test
    @DisplayName("Different tokens should produce different hashes")
    void differentTokensShouldProduceDifferentHashes(){
        String token1 = generator.generateToken();
        String hash1 = generator.hashToken(token1);
        String hash = generator.hashToken(token);

        assertNotEquals(hash,hash1);
    }

    @Test
    @DisplayName("SHA-256 output should contain 64 hexadecimal characters")
    void sha256OutputShouldBe64CharacterHexadecimal(){
        String hash = generator.hashToken(token);
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

}
