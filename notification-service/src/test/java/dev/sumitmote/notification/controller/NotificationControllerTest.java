package dev.sumitmote.notification.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.sumitmote.notification.entity.Notification;
import dev.sumitmote.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerTest {

    private MockMvc mockMvc;
    private StubNotificationRepository repository;

    static class StubNotificationRepository implements NotificationRepository {
        final Map<Long, Notification> data = new HashMap<>();
        long idGen = 1L;

        @Override
        public List<Notification> findTop50ByOrderByIdDesc() {
            return new ArrayList<>(data.values());
        }

        @Override
        public long countByReadFalse() {
            return data.values().stream().filter(n -> !n.isRead()).count();
        }

        @Override
        public int markAllRead() {
            int count = data.size();
            return count;
        }

        @Override
        public void deleteById(Long id) {
            data.remove(id);
        }

        @Override
        public void deleteAll() {
            data.clear();
        }

        // Remaining dummy JpaRepository methods
        @Override public <S extends Notification> S save(S entity) {
            data.put(idGen++, entity);
            return entity;
        }
        @Override public List<Notification> findAll() { return new ArrayList<>(data.values()); }
        @Override public Optional<Notification> findById(Long id) { return Optional.ofNullable(data.get(id)); }
        @Override public boolean existsById(Long id) { return data.containsKey(id); }
        @Override public long count() { return data.size(); }
        @Override public void delete(Notification entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends Notification> entities) {}
        @Override public <S extends Notification> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<Notification> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public void flush() {}
        @Override public <S extends Notification> S saveAndFlush(S entity) { return entity; }
        @Override public <S extends Notification> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<Notification> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public Notification getOne(Long id) { return null; }
        @Override public Notification getById(Long id) { return null; }
        @Override public Notification getReferenceById(Long id) { return null; }
        @Override public <S extends Notification> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends Notification> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends Notification> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends Notification> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends Notification> long count(Example<S> example) { return 0; }
        @Override public <S extends Notification> boolean exists(Example<S> example) { return false; }
        @Override public <S extends Notification, R> R findBy(Example<S> example, java.util.function.Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<Notification> findAll(Sort sort) { return List.of(); }
        @Override public Page<Notification> findAll(Pageable pageable) { return null; }
    }

    @BeforeEach
    void setUp() {
        repository = new StubNotificationRepository();
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(repository)).build();
    }

    @Test
    void listNotifications() throws Exception {
        repository.data.put(1L, new Notification("ORDER_PLACED", "ORD-1", "Order placed"));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderId").value("ORD-1"));
    }

    @Test
    void unreadCount() throws Exception {
        repository.data.put(1L, new Notification("ORDER_PLACED", "ORD-1", "Order placed"));

        mockMvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void markAllRead() throws Exception {
        repository.data.put(1L, new Notification("ORDER_PLACED", "ORD-1", "Order placed"));

        mockMvc.perform(put("/api/notifications/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(1));
    }

    @Test
    void deleteNotification() throws Exception {
        repository.data.put(1L, new Notification("ORDER_PLACED", "ORD-1", "Order placed"));

        mockMvc.perform(delete("/api/notifications/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deleteAllNotifications() throws Exception {
        repository.data.put(1L, new Notification("ORDER_PLACED", "ORD-1", "Order placed"));
        repository.data.put(2L, new Notification("ORDER_CANCELLED", "ORD-2", "Order cancelled"));

        mockMvc.perform(delete("/api/notifications"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
