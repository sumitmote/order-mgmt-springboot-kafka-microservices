package dev.sumitmote.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import dev.sumitmote.auth.dto.TokenResponse;
import dev.sumitmote.auth.entity.AppUser;
import dev.sumitmote.auth.entity.RefreshToken;
import dev.sumitmote.auth.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issues short-lived RS256 access tokens and rotating, server-side refresh tokens. */
@Service
public class TokenService {

    static final String ISSUER = "kafka-order-auth";

    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokens;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public TokenService(JwtEncoder jwtEncoder,
                        RefreshTokenRepository refreshTokens,
                        @Value("${auth.jwt.access-token-minutes}") long accessMinutes,
                        @Value("${auth.jwt.refresh-token-days}") long refreshDays) {
        this.jwtEncoder = jwtEncoder;
        this.refreshTokens = refreshTokens;
        this.accessTtl = Duration.ofMinutes(accessMinutes);
        this.refreshTtl = Duration.ofDays(refreshDays);
    }

    @Transactional
    public TokenResponse issue(AppUser user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(accessTtl))
                .claim("email", user.getEmail())
                .claim("roles", user.getRoles().stream().sorted().toList())
                .build();
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();

        String refreshToken = UUID.randomUUID() + "." + UUID.randomUUID();
        refreshTokens.save(new RefreshToken(sha256(refreshToken), user, now.plus(refreshTtl)));

        return new TokenResponse(accessToken, refreshToken, "Bearer", accessTtl.toSeconds());
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
