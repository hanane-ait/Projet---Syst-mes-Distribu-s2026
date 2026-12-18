package org.example.notificationservice.repositories;
import org.example.notificationservice.entities.Notification; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface NotificationRepository extends JpaRepository<Notification,Long>{boolean existsByEventId(String eventId); List<Notification> findByCustomerIdOrderByCreatedAtDesc(String customerId);}
