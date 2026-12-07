package dev.sumitmote.auth.controller;

import java.util.List;
import java.util.Map;

import dev.sumitmote.auth.dto.AdminUserRequest;
import dev.sumitmote.auth.dto.LoginRequest;
import dev.sumitmote.auth.dto.RefreshRequest;
import dev.sumitmote.auth.dto.RegisterRequest;
import dev.sumitmote.auth.dto.TokenResponse;
import dev.sumitmote.auth.entity.AppUser;
import dev.sumitmote.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        // Register new user and return access and refresh tokens
        if (request == null) {
            throw new IllegalArgumentException("Registration request is required");
        }
        return authService.register(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        // Authenticate user and return tokens on successful credentials match
        if (request == null) {
            throw new IllegalArgumentException("Login request is required");
        }
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        // Rotate refresh token and issue new access/refresh token pair
        if (request == null || request.refreshToken() == null) {
            throw new IllegalArgumentException("Refresh token is required");
        }
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        // Invalidate refresh token to prevent token reuse
        if (request == null || request.refreshToken() == null) {
            throw new IllegalArgumentException("Refresh token is required");
        }
        authService.logout(request.refreshToken());
    }

    /** Returns the identity and roles carried by the caller's access token. */
    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        // Return current authenticated user info from JWT
        if (jwt == null) {
            throw new IllegalArgumentException("JWT is required");
        }
        List<String> roles = jwt.getClaimAsStringList("roles");
        return Map.of(
                "username", jwt.getSubject(),
                "email", String.valueOf(jwt.getClaim("email")),
                "roles", roles == null ? List.of() : roles);
    }

    @GetMapping("/admin/users")
    public List<AppUser> listUsers(@AuthenticationPrincipal Jwt jwt) {
        // List all registered users (admin only)
        requireAdmin(jwt);
        return authService.listUsers();
    }

    @PutMapping("/admin/users/{id}")
    public AppUser updateUser(@PathVariable Long id, @Valid @RequestBody AdminUserRequest request,
                              @AuthenticationPrincipal Jwt jwt) {
        // Update user details with admin privileges
        if (id == null || id <= 0 || request == null) {
            throw new IllegalArgumentException("User ID and request are required");
        }
        requireAdmin(jwt);
        return authService.updateUser(id, request);
    }

    @DeleteMapping("/admin/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        // Delete user and associated tokens (admin only)
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("User ID is required");
        }
        requireAdmin(jwt);
        authService.deleteUser(id);
    }

    private static void requireAdmin(Jwt jwt) {
        // Enforce admin role requirement
        if (jwt == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required");
        }
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null || !roles.contains("ROLE_ADMIN")) {
            throw new org.springframework.security.access.AccessDeniedException("Admin role required");
        }
    }
}