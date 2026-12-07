package dev.sumitmote.auth.controller;

import java.util.ArrayList;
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
        return authService.register(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
    }

    /** Returns the identity and roles carried by the caller's access token. */
    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return Map.of(
                "username", jwt.getSubject(),
                "email", String.valueOf(jwt.getClaim("email")),
                "roles", roles == null ? List.of() : roles);
    }

    @GetMapping("/admin/users")
    public List<AppUser> listUsers(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return authService.listUsers();
    }

    @PutMapping("/admin/users/{id}")
    public AppUser updateUser(@PathVariable Long id, @Valid @RequestBody AdminUserRequest request,
                              @AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return authService.updateUser(id, request);
    }

    @DeleteMapping("/admin/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        authService.deleteUser(id);
    }

    private static void requireAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null || !roles.contains("ROLE_ADMIN")) {
            throw new org.springframework.security.access.AccessDeniedException("Admin role required");
        }
    }
}