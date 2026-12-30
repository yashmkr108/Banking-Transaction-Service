
package com.yash.banking_transaction_service.service;

import com.yash.banking_transaction_service.dto.TransferCompletedEmailPayload;
import com.yash.banking_transaction_service.entity.OutboxEvent;
import com.yash.banking_transaction_service.exceptions.email.EmailDeliveryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private EmailService emailService;

    private OutboxEvent event;
    private TransferCompletedEmailPayload payload;

    @BeforeEach
    void setUp() {
        event = mock(OutboxEvent.class);

        payload = new TransferCompletedEmailPayload(
                "TRF-123",
                "ACC-123456",
                "customer@example.com",
                new BigDecimal("1000.00")
        );

        when(event.getPayload()).thenReturn("valid-json");
    }

    // ---------------- sendTransferCompletedEmail() ----------------

    @Test
    void shouldSendTransferCompletedEmailSuccessfully() throws Exception {

        when(objectMapper.readValue(
                "valid-json",
                TransferCompletedEmailPayload.class
        )).thenReturn(payload);

        emailService.sendTransferCompletedEmail(event);

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(captor.capture());

        SimpleMailMessage message = captor.getValue();

        assertArrayEquals(
                new String[]{"customer@example.com"},
                message.getTo()
        );

        assertEquals("Transfer Completed", message.getSubject());

        assertEquals(
                "Your transfer TRF-123 has been completed.\n\n"
                        + "Amount: 1000.00\n"
                        + "Destination Account: ACC-123456",
                message.getText()
        );

        verify(objectMapper).readValue(
                "valid-json",
                TransferCompletedEmailPayload.class
        );
    }

    @Test
    void shouldThrowEmailDeliveryExceptionWhenMailSendingFails()
            throws Exception {

        when(objectMapper.readValue(
                "valid-json",
                TransferCompletedEmailPayload.class
        )).thenReturn(payload);

        MailException mailException =
                new MailException("SMTP server unavailable") {};

        doThrow(mailException)
                .when(mailSender)
                .send(any(SimpleMailMessage.class));

        EmailDeliveryException exception = assertThrows(
                EmailDeliveryException.class,
                () -> emailService.sendTransferCompletedEmail(event)
        );

        assertEquals(
                "Failed to send transfer completion email",
                exception.getMessage()
        );

        assertSame(mailException, exception.getCause());

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void shouldPropagateExceptionWhenPayloadDeserializationFails()
            throws Exception {

        JacksonException jacksonException =
                new JacksonException("Invalid JSON") {};

        when(objectMapper.readValue(
                "valid-json",
                TransferCompletedEmailPayload.class
        )).thenThrow(jacksonException);

        assertThrows(
                JacksonException.class,
                () -> emailService.sendTransferCompletedEmail(event)
        );

        verifyNoInteractions(mailSender);
    }
}
