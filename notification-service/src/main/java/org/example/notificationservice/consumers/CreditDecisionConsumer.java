package org.example.notificationservice.consumers;
import org.example.notificationservice.dto.CreditEvent; import org.example.notificationservice.services.NotificationService; import org.springframework.kafka.annotation.KafkaListener; import org.springframework.stereotype.Component;
@Component public class CreditDecisionConsumer {private final NotificationService service; public CreditDecisionConsumer(NotificationService service){this.service=service;}
 @KafkaListener(topics="credit.request.decided",groupId="notification-service") public void onDecision(CreditEvent event){service.processDecision(event);}}
