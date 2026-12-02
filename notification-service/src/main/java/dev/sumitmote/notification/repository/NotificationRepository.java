package dev.sumitmote.notification.repository;

import java.util.List;

import dev.sumitmote.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop50ByOrderByIdDesc();

    long countByReadFalse();

    @Modifying
    @Transactional
    @Query("update Notification n set n.read = true where n.read = false")
    int markAllRead();
}
