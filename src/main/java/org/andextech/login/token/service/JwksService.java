package org.andextech.login.token.service;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class JwksService {

    @ConfigProperty(name = "mp.jwt.verify.publickey.location", defaultValue = "jwt/dev-publicKey.pem")
    String publicKeyLocation;

    @ConfigProperty(name = "login.jwt.key-id", defaultValue = "andextech-auth-key-1")
    String keyId;

    private Map<String, Object> cachedJwks;

    @PostConstruct
    void init() {
        this.cachedJwks = buildJwksPayload();
    }

    public Map<String, Object> getJwks() {
        return cachedJwks;
    }

    private Map<String, Object> buildJwksPayload() {
        try {
            String pem = loadKeyContent(publicKeyLocation);
            String cleaned = pem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");

            byte[] decoded = Base64.getDecoder().decode(cleaned);
            X509EncodedKeySpec spec = new X509EncodedKeySpec(decoded);
            RSAPublicKey rsaPublicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(spec);

            String n = base64UrlUnsigned(rsaPublicKey.getModulus());
            String e = base64UrlUnsigned(rsaPublicKey.getPublicExponent());

            Map<String, Object> jwk = Map.of(
                    "kty", "RSA",
                    "use", "sig",
                    "alg", "RS256",
                    "kid", keyId,
                    "n", n,
                    "e", e
            );
            return Map.of("keys", List.of(jwk));
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo cargar la llave publica RSA para JWKS desde: " + publicKeyLocation, ex);
        }
    }

    private String loadKeyContent(String location) throws Exception {
        String trimmed = location.trim();
        if (trimmed.startsWith("file:")) {
            return Files.readString(Path.of(trimmed.substring("file:".length())), StandardCharsets.UTF_8);
        }
        if (trimmed.startsWith("classpath:")) {
            trimmed = trimmed.substring("classpath:".length());
        }
        Path path = Path.of(trimmed);
        if (Files.exists(path)) {
            return Files.readString(path, StandardCharsets.UTF_8);
        }
        String cpPath = trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
        try (InputStream is = Thread.currentThread().getContextClassLoader().getResourceAsStream(cpPath)) {
            if (is == null) {
                throw new IllegalStateException("Recurso no encontrado: " + location);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String base64UrlUnsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] unsigned = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, unsigned, 0, unsigned.length);
            bytes = unsigned;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
