package dev.sumitmote.notification.controller;

import java.util.List;
import java.util.Map;

import dev.sumitmote.notification.entity.Notification;
import dev.sumitmote.notification.repository.NotificationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository repository;

    public NotificationController(NotificationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Notification> list() {
        return repository.findTop50ByOrderByIdDesc();
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        return Map.of("count", repository.countByReadFalse());
    }

    @PutMapping("/read-all")
    public Map<String, Integer> readAll() {
        return Map.of("updated", repository.markAllRead());
    }
}
