package org.example.notificationservice.services;

import org.example.notificationservice.dto.CreditEvent;
import org.example.notificationservice.entities.Notification;
import org.example.notificationservice.repositories.NotificationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void processDecision(CreditEvent event) {

        // Vérifier les informations essentielles de l'événement
        if (event.eventId() == null
                || event.customerId() == null
                || event.creditReference() == null
                || event.status() == null) {
            return;
        }

        // Accepter uniquement les décisions finales
        if (!event.status().equals("ACCEPTED")
                && !event.status().equals("REJECTED")) {
            return;
        }

        // Éviter de traiter deux fois le même événement
        if (repository.existsByEventId(event.eventId())) {
            return;
        }

        // Construire le message destiné au client
        String message;

        if (event.status().equals("ACCEPTED")) {
            message = "Votre demande " + event.creditReference()
                    + " a été acceptée";
        } else {
            message = "Votre demande " + event.creditReference()
                    + " a été refusée";
        }

        if (event.reason() != null && !event.reason().isBlank()) {
            message += ". Motif : " + event.reason();
        }

        // Enregistrer la notification dans PostgreSQL
        repository.save(new Notification(
                event.eventId(),
                event.customerId(),
                event.creditReference(),
                event.status(),
                message
        ));
    }

    @Transactional(readOnly = true)
    public List<Notification> mine(String customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }
}
