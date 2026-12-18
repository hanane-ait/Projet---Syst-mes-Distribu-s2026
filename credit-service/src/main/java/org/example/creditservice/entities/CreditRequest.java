package org.example.creditservice.entities;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name="credit_requests", indexes=@Index(name="idx_credit_customer", columnList="customer_id"))
public class CreditRequest {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false, unique=true, length=40) private String reference;
 @Column(name="customer_id", nullable=false, length=100) private String customerId;
 @Column(nullable=false, precision=19, scale=2) private BigDecimal amount;
 @Column(name="duration_months", nullable=false) private Integer durationMonths;
 @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private CreditStatus status;
 @Column(length=500) private String decisionReason;
 @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private RequestSource source;
 @Column(nullable=false) private Instant createdAt;
 private Instant decidedAt;
 protected CreditRequest() {}
 public CreditRequest(String reference,String customerId,BigDecimal amount,Integer durationMonths,RequestSource source) {
  this.reference=reference; this.customerId=customerId; this.amount=amount; this.durationMonths=durationMonths;
  this.source=source; this.status=CreditStatus.PENDING; this.createdAt=Instant.now();
 }
 public void decide(CreditStatus decision,String reason) {
  if(status != CreditStatus.PENDING) throw new IllegalStateException("Cette demande a déjà été traitée.");
  if(decision != CreditStatus.ACCEPTED && decision != CreditStatus.REJECTED) throw new IllegalArgumentException("Décision invalide.");
  if(decision == CreditStatus.REJECTED && (reason == null || reason.isBlank())) throw new IllegalArgumentException("Le motif du refus est obligatoire.");
  this.status=decision; this.decisionReason=reason; this.decidedAt=Instant.now();
 }
 public Long getId(){return id;} public String getReference(){return reference;} public String getCustomerId(){return customerId;}
 public BigDecimal getAmount(){return amount;} public Integer getDurationMonths(){return durationMonths;} public CreditStatus getStatus(){return status;}
 public String getDecisionReason(){return decisionReason;} public RequestSource getSource(){return source;} public Instant getCreatedAt(){return createdAt;} public Instant getDecidedAt(){return decidedAt;}
}
