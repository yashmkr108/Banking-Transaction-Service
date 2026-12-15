package com.yash.banking_transaction_service.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ErrorValidationResponse(
        int status,
        String message,
        Map<String, List<String>> errors,
        Instant timestamp
) { }
