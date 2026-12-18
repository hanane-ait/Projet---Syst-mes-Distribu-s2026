package org.example.creditservice.dto;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.creditservice.entities.CreditStatus;
public record DecisionRequest(@NotNull CreditStatus decision, @Size(max=500) String reason) {}
