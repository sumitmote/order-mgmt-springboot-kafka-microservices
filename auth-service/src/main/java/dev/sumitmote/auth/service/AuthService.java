package dev.sumitmote.auth.service;

import dev.sumitmote.auth.dto.AdminUserRequest;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import dev.sumitmote.auth.dto.LoginRequest;
import dev.sumitmote.auth.dto.RegisterRequest;
import dev.sumitmote.auth.dto.TokenResponse;
import dev.sumitmote.auth.entity.AppUser;
import dev.sumitmote.auth.entity.RefreshToken;
import dev.sumitmote.auth.repository.RefreshTokenRepository;
import dev.sumitmote.auth.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    public static final String ROLE_CUSTOMER = "ROLE_CUSTOMER";
    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
                       PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    /** Self-registration always creates a customer. Admins are created by the seeder only. */
    @Transactional
    public TokenResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username()) || users.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username or email already in use");
        }
        AppUser user = users.save(new AppUser(
                request.username(),
                request.email(),
                passwordEncoder.encode(request.password()),
                "local",
                Set.of(ROLE_CUSTOMER)));
        return tokenService.issue(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        AppUser user = users.findByUsername(request.username())
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        return tokenService.issue(user);
    }

    /** Rotates the refresh token: the presented one is deleted and a new pair is returned. */
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(TokenService.sha256(refreshToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        refreshTokens.delete(stored);
        if (stored.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }
        return tokenService.issue(stored.getUser());
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(TokenService.sha256(refreshToken)).ifPresent(refreshTokens::delete);
    }

    /**
     * Finds the local account with the same email as a Google/Slack login, or creates one
     * with the customer role. Linking by verified email keeps one account per person.
     */
    @Transactional
    public AppUser findOrCreateOAuthUser(String provider, String email) {
        return users.findByEmail(email).orElseGet(() -> {
            String base = email.substring(0, email.indexOf('@')).replaceAll("[^A-Za-z0-9_.-]", "");
            String username = base.isBlank() ? "user" : base;
            int suffix = 1;
            while (users.existsByUsername(username)) {
                username = base + suffix++;
            }
            return users.save(new AppUser(username, email, null, provider, Set.of(ROLE_CUSTOMER)));
        });
    }

    public List<AppUser> listUsers() {
        return users.findAll();
    }

    @Transactional
    public AppUser updateUser(Long userId, AdminUserRequest request) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!request.email().equals(user.getEmail()) && users.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
        }
        user.setEmail(request.email());
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        return users.save(user);
    }

    @Transactional
    public void deleteUser(Long userId) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        refreshTokens.deleteByUser(user);
        users.delete(user);
    }
}