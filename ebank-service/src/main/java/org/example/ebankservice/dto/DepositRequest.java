package org.example.ebankservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record DepositRequest(

        @NotBlank
        String accountId,

        @NotNull
        @DecimalMin(value = "0.01")
        BigDecimal amount

) {}