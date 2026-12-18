package org.example.notificationservice.dto;
import java.math.BigDecimal; import java.time.Instant;
public record CreditEvent(String eventId,String eventType,String creditReference,String customerId,BigDecimal amount,Integer durationMonths,String status,String source,String reason,Instant occurredAt){}
