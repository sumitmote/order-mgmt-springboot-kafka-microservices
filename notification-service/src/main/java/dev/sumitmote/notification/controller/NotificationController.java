package dev.sumitmote.notification.controller;

import java.util.List;
import java.util.Map;

import dev.sumitmote.notification.entity.Notification;
import dev.sumitmote.notification.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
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
        // Retrieve last 50 notifications in descending order
        List<Notification> notifications = repository.findTop50ByOrderByIdDesc();
        return notifications != null ? notifications : List.of();
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        // Count total unread notifications
        long count = repository.countByReadFalse();
        return Map.of("count", count >= 0 ? count : 0);
    }

    @PutMapping("/read-all")
    public Map<String, Integer> readAll() {
        // Mark all notifications as read and return updated count
        int updated = repository.markAllRead();
        return Map.of("updated", updated >= 0 ? updated : 0);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        // Delete specific notification by ID
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Notification ID must be a positive number");
        }
        repository.deleteById(id);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAll() {
        // Delete all notifications permanently
        repository.deleteAll();
    }
}
