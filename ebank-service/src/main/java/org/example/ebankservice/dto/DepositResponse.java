package org.example.ebankservice.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record DepositResponse(
        String transactionId,
        String accountId,
        BigDecimal amount,
        String status,
        Instant createdAt,
        Instant confirmedAt
) {}