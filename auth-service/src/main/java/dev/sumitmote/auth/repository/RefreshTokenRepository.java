package dev.sumitmote.auth.repository;

import java.util.Optional;

import dev.sumitmote.auth.entity.AppUser;
import dev.sumitmote.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    long deleteByUser(AppUser user);
}