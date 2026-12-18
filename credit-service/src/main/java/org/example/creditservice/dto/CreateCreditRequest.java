package org.example.creditservice.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record CreateCreditRequest(@NotNull @DecimalMin("100.00") @Digits(integer=17,fraction=2) BigDecimal amount,
 @NotNull @Min(1) @Max(360) Integer durationMonths) {}
