package com.yash.banking_transaction_service.controller;

import com.yash.banking_transaction_service.dto.CreateTransferRequest;
import com.yash.banking_transaction_service.dto.TransferResponse;
import com.yash.banking_transaction_service.enums.TransferStatus;
import com.yash.banking_transaction_service.orchestration.TransferOrchestrator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransferController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransferOrchestrator transferOrchestrator;

    @Test
    @DisplayName("Should execute transfer successfully")
    void shouldExecuteTransferSuccessfully() throws Exception {

        Authentication authentication = mock(Authentication.class);
        String idempotencyKey = "transfer-001";

        TransferResponse expectedResponse = new TransferResponse(
                "TRF-1001",
                "1000001",
                "1000002",
                new BigDecimal("500.00"),
                TransferStatus.COMPLETED,
                Instant.parse("2026-01-01T10:00:00Z"),
                Instant.parse("2026-01-01T10:00:00Z")
        );

        when(transferOrchestrator.createAndExecute(
                eq(authentication),
                eq(idempotencyKey),
                any(CreateTransferRequest.class)
        )).thenReturn(expectedResponse);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": "1000002",
                                "amount": 500.00
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reference").value("TRF-1001"))
                .andExpect(jsonPath("$.sourceAccountNumber").value("1000001"))
                .andExpect(jsonPath("$.destinationAccountNumber").value("1000002"))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(transferOrchestrator).createAndExecute(
                eq(authentication),
                eq(idempotencyKey),
                any(CreateTransferRequest.class)
        );
    }

    @Test
    @DisplayName("Should reject blank source account number")
    void shouldRejectBlankSourceAccountNumber() throws Exception {

        Authentication authentication = mock(Authentication.class);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", "transfer-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "",
                                "destinationAccountNumber": "1000002",
                                "amount": 500
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }

    @Test
    @DisplayName("Should reject blank destination account number")
    void shouldRejectBlankDestinationAccountNumber() throws Exception {

        Authentication authentication = mock(Authentication.class);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", "transfer-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": " ",
                                "amount": 500
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }

    @Test
    @DisplayName("Should reject amount below minimum")
    void shouldRejectAmountBelowMinimum() throws Exception {

        Authentication authentication = mock(Authentication.class);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", "transfer-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": "1000002",
                                "amount": 0
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }

    @Test
    @DisplayName("Should reject amount with more than two decimal places")
    void shouldRejectAmountWithMoreThanTwoDecimalPlaces() throws Exception {

        Authentication authentication = mock(Authentication.class);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", "transfer-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": "1000002",
                                "amount": 100.123
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }

    @Test
    @DisplayName("Should reject missing idempotency key")
    void shouldRejectMissingIdempotencyKey() throws Exception {

        Authentication authentication = mock(Authentication.class);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": "1000002",
                                "amount": 500
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }

    @Test
    @DisplayName("Should reject blank idempotency key")
    void shouldRejectBlankIdempotencyKey() throws Exception {

        Authentication authentication = mock(Authentication.class);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", " ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": "1000002",
                                "amount": 500
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }

    @Test
    @DisplayName("Should reject idempotency key exceeding 100 characters")
    void shouldRejectIdempotencyKeyExceedingMaximumLength() throws Exception {

        Authentication authentication = mock(Authentication.class);
        String idempotencyKey = "a".repeat(101);

        mockMvc.perform(post("/api/transfer")
                        .principal(authentication)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "sourceAccountNumber": "1000001",
                                "destinationAccountNumber": "1000002",
                                "amount": 500
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(transferOrchestrator);
    }


}