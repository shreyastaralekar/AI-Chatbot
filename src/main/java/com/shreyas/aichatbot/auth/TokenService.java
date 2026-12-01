package com.shreyas.aichatbot.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Issues and verifies short-lived, HMAC-signed tokens used by the "forgot password" flow.
 * <p>
 * Tokens are stateless (nothing is stored server-side) and carry a fingerprint of the user's
 * current password hash. Once the password is changed the fingerprint no longer matches,
 * which makes every reset token single-use automatically.
 */
@Component
public class TokenService {

    public static final String KIND_CHALLENGE = "c";
    public static final String KIND_RESET = "r";

    public record Claims(long userId, String questionKey, String fingerprint) {
    }

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final byte[] secret;

    public TokenService(@Value("${app.security.token-secret:}") String configuredSecret) {
        if (configuredSecret == null || configuredSecret.isBlank()) {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.secret = random;
            log.warn("APP_TOKEN_SECRET is not set - using a random secret. Password-reset tokens will be "
                    + "invalidated on every restart and will not work across multiple instances.");
        } else {
            this.secret = configuredSecret.getBytes(StandardCharsets.UTF_8);
        }
    }

    public String issue(String kind, long userId, String questionKey, Duration ttl, String fingerprint) {
        long expires = Instant.now().plus(ttl).getEpochSecond();
        String payload = String.join("|", kind, Long.toString(userId), questionKey, Long.toString(expires), fingerprint);
        String encoded = B64.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + B64.encodeToString(hmac(encoded));
    }

    public Optional<Claims> parse(String token, String expectedKind) {
        try {
            if (token == null || token.length() > 1024) return Optional.empty();
            int dot = token.indexOf('.');
            if (dot <= 0 || dot == token.length() - 1) return Optional.empty();

            String encoded = token.substring(0, dot);
            byte[] signature = B64D.decode(token.substring(dot + 1));
            if (!MessageDigest.isEqual(signature, hmac(encoded))) return Optional.empty();

            String[] parts = new String(B64D.decode(encoded), StandardCharsets.UTF_8).split("\\|", -1);
            if (parts.length != 5 || !parts[0].equals(expectedKind)) return Optional.empty();
            if (Instant.now().getEpochSecond() > Long.parseLong(parts[3])) return Optional.empty();

            return Optional.of(new Claims(Long.parseLong(parts[1]), parts[2], parts[4]));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    /** Short fingerprint of a password hash; changes whenever the password changes. */
    public static String fingerprint(String passwordHash) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(passwordHash.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
