package de.tki.comfyuicompanion.service.impl.bridge;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Fail-closed bearer comparison shared by the reactive API filter, the WebFlux bridge
 * controller and the embedded JDK HTTP server.
 */
public final class BridgeBearerAuth {

    private BridgeBearerAuth() {
    }

    /**
     * Accepts a request only when a non-blank token is armed and the header matches
     * {@code Bearer <token>} exactly. A missing or blank token is rejected.
     *
     * @param expectedToken token stored after vault unlock, or {@code null} when not armed
     * @param authHeader    raw {@code Authorization} header, or {@code null}
     * @return {@code true} when the header matches the armed token
     */
    public static boolean isAuthorized(String expectedToken, String authHeader) {
        if (expectedToken == null || expectedToken.isBlank()) {
            return false;
        }
        if (authHeader == null) {
            return false;
        }
        String expected = "Bearer " + expectedToken.trim();
        return MessageDigest.isEqual(
                authHeader.trim().getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }
}
