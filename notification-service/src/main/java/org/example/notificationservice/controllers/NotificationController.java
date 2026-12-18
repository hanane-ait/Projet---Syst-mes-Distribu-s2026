package org.example.notificationservice.controllers;
import org.example.notificationservice.entities.Notification; import org.example.notificationservice.services.NotificationService; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import java.util.List;
@RestController @RequestMapping("/notifications") public class NotificationController {private final NotificationService service; public NotificationController(NotificationService service){this.service=service;}
 @GetMapping("/me") public List<Notification> mine(Authentication auth){return service.mine(auth.getName());}}
