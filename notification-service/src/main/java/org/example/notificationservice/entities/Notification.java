package org.example.notificationservice.entities;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="notifications",uniqueConstraints=@UniqueConstraint(name="uk_notification_event",columnNames="event_id"))
public class Notification {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="event_id",nullable=false,unique=true,length=80) private String eventId;
 @Column(name="customer_id",nullable=false,length=100) private String customerId;
 @Column(name="credit_reference",nullable=false,length=40) private String creditReference;
 @Column(nullable=false,length=30) private String decision;
 @Column(length=500) private String message;
 @Column(nullable=false) private Instant createdAt;
 protected Notification(){}
 public Notification(String eventId,String customerId,String creditReference,String decision,String message){this.eventId=eventId;this.customerId=customerId;this.creditReference=creditReference;this.decision=decision;this.message=message;this.createdAt=Instant.now();}
 public Long getId(){return id;} public String getEventId(){return eventId;} public String getCustomerId(){return customerId;} public String getCreditReference(){return creditReference;} public String getDecision(){return decision;} public String getMessage(){return message;} public Instant getCreatedAt(){return createdAt;}
}
