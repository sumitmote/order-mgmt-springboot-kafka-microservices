package dev.sumitmote.order.repository;

import dev.sumitmote.order.entity.CustomerWallet;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerWalletRepository extends JpaRepository<CustomerWallet, String> {
}
