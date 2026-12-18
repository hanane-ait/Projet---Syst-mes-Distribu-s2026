
package org.example.creditservice.events;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

@Component
public class CreditEventPublisher {

 private final KafkaTemplate<String, CreditEvent> kafka;

 public CreditEventPublisher(
         KafkaTemplate<String, CreditEvent> kafka) {
  this.kafka = kafka;
 }

 @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
 public void publishAfterCommit(CreditEvent event) {

  kafka.send(
          event.eventType(),
          event.creditReference(),
          event
  );
 }
}
