package dev.sumitmote.auth.service;

import java.util.Set;

import dev.sumitmote.auth.entity.AppUser;
import dev.sumitmote.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin account on startup if it does not exist yet. */
@Component
public class AdminSeeder implements CommandLineRunner {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminPassword;
    private final String adminEmail;

    public AdminSeeder(UserRepository users, PasswordEncoder passwordEncoder,
                       @Value("${auth.admin.username}") String adminUsername,
                       @Value("${auth.admin.password}") String adminPassword,
                       @Value("${auth.admin.email}") String adminEmail) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.adminEmail = adminEmail;
    }

    @Override
    public void run(String... args) {
        if (users.existsByUsername(adminUsername)) {
            return;
        }
        users.save(new AppUser(adminUsername, adminEmail, passwordEncoder.encode(adminPassword), "local",
                Set.of(AuthService.ROLE_ADMIN, AuthService.ROLE_CUSTOMER)));
    }
}
