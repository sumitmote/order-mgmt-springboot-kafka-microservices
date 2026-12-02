package dev.sumitmote.order.repository;

import java.util.List;

import dev.sumitmote.order.entity.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<CustomerOrder, String> {

    List<CustomerOrder> findAllByOrderByCreatedAtDesc();
}
