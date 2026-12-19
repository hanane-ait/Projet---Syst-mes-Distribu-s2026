
package org.example.notificationservice.consumers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.example.notificationservice.dto.CreditEvent;
import org.example.notificationservice.services.NotificationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CreditDecisionConsumer {

 private static final Logger log =
         LoggerFactory.getLogger(CreditDecisionConsumer.class);

 private final NotificationService service;
 private final ObjectMapper objectMapper;

 public CreditDecisionConsumer(
         NotificationService service,
         ObjectMapper objectMapper) {

  this.service = service;
  this.objectMapper = objectMapper;
 }

 @KafkaListener(
         topics = "credit.request.decided",
         groupId = "notification-service"
 )
 public void onDecision(String payload) {

  try {
   JsonNode node = objectMapper.readTree(payload);

   if (node == null || !node.isObject()) {
    log.warn(
            "Message Kafka ignoré : format CreditEvent invalide. Contenu : {}",
            payload
    );
    return;
   }

   CreditEvent event =
           objectMapper.treeToValue(node, CreditEvent.class);

   service.processDecision(event);

  } catch (Exception e) {
   log.error(
           "Impossible de traiter le message Kafka : {}",
           payload,
           e
   );
  }
 }
}
