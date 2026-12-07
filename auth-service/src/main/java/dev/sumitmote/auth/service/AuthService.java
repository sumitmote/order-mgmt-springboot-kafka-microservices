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
        // Validate registration request and check for duplicate users
        if (request == null || request.username() == null || request.email() == null || request.password() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username, email, and password are required");
        }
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
        // Validate login credentials against stored password hash
        if (request == null || request.username() == null || request.password() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username and password are required");
        }
        AppUser user = users.findByUsername(request.username())
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        return tokenService.issue(user);
    }

    /** Rotates the refresh token: the presented one is deleted and a new pair is returned. */
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        // Validate token hash and check expiration before issuing new pair
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Refresh token is required");
        }
        RefreshToken stored = refreshTokens.findByTokenHash(TokenService.sha256(refreshToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        if (stored.getExpiresAt() != null && stored.getExpiresAt().isBefore(Instant.now())) {
            refreshTokens.delete(stored);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }
        refreshTokens.delete(stored);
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
        // Link or create OAuth user using verified email address
        if (provider == null || provider.isBlank() || email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provider and email are required");
        }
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
        // Update user details with conflict check for duplicate email
        if (userId == null || request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User ID and request are required");
        }
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (request.email() != null && !request.email().equals(user.getEmail()) && users.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
        }
        if (request.email() != null) {
            user.setEmail(request.email());
        }
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        return users.save(user);
    }

    @Transactional
    public void deleteUser(Long userId) {
        // Delete user and clean up all associated refresh tokens
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User ID is required");
        }
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        refreshTokens.deleteByUser(user);
        users.delete(user);
    }
}