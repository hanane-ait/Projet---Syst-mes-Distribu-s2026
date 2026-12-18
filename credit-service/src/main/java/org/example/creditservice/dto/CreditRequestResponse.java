package org.example.creditservice.dto;
import org.example.creditservice.entities.*;
import java.math.BigDecimal;
import java.time.Instant;
public record CreditRequestResponse(String reference,String customerId,BigDecimal amount,Integer durationMonths,
 CreditStatus status,String decisionReason,RequestSource source,Instant createdAt,Instant decidedAt) {
 public static CreditRequestResponse from(CreditRequest r){return new CreditRequestResponse(r.getReference(),r.getCustomerId(),r.getAmount(),r.getDurationMonths(),r.getStatus(),r.getDecisionReason(),r.getSource(),r.getCreatedAt(),r.getDecidedAt());}
}
