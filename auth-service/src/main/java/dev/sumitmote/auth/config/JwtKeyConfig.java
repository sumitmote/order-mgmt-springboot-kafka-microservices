package dev.sumitmote.auth.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/**
 * Loads the RSA key pair used to sign access tokens. If no key files exist yet,
 * a new pair is generated and written to the key directory (never commit it).
 */
@Configuration
public class JwtKeyConfig {

    private static final String KEY_ID = "auth-key-1";

    @Bean
    public RSAKey rsaKey(@Value("${auth.jwt.key-dir}") String keyDir) throws Exception {
        Path dir = Path.of(keyDir);
        Path privatePath = dir.resolve("jwt-private.pem");
        Path publicPath = dir.resolve("jwt-public.pem");

        KeyPair keyPair;
        if (Files.exists(privatePath) && Files.exists(publicPath)) {
            keyPair = readKeyPair(privatePath, publicPath);
        } else {
            keyPair = generateKeyPair();
            Files.createDirectories(dir);
            writePem(privatePath, "PRIVATE KEY", keyPair.getPrivate().getEncoded());
            writePem(publicPath, "PUBLIC KEY", keyPair.getPublic().getEncoded());
        }

        return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .keyID(KEY_ID)
                .build();
    }

    @Bean
    public JWKSource<SecurityContext> jwkSource(RSAKey rsaKey) {
        return new ImmutableJWKSet<>(new JWKSet(rsaKey));
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAKey rsaKey) {
        // Use Spring Security's default JWT encoder with Nimbus backend
        JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(rsaKey));
        return new org.springframework.security.oauth2.jwt.NimbusJwtEncoder(jwkSource);
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAKey rsaKey) throws Exception {
        return NimbusJwtDecoder.withPublicKey(rsaKey.toRSAPublicKey()).build();
    }

    private static KeyPair generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static KeyPair readKeyPair(Path privatePath, Path publicPath) throws Exception {
        java.security.KeyFactory factory = java.security.KeyFactory.getInstance("RSA");
        byte[] privateBytes = decodePem(Files.readString(privatePath));
        byte[] publicBytes = decodePem(Files.readString(publicPath));
        return new KeyPair(
                factory.generatePublic(new X509EncodedKeySpec(publicBytes)),
                factory.generatePrivate(new PKCS8EncodedKeySpec(privateBytes)));
    }

    private static void writePem(Path path, String label, byte[] der) throws Exception {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
        Files.writeString(path, "-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n");
    }

    private static byte[] decodePem(String pem) {
        String base64 = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64);
    }
}
