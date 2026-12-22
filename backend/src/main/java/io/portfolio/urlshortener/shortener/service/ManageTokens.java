package io.portfolio.urlshortener.shortener.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Manage tokens: the secret returned once when a link is created, required to change or delete
 * it. The database keeps only the SHA-256 hash, so a leaked table hands out no edit rights.
 */
public final class ManageTokens {

    private static final int HASH_LENGTH = 64;

    private ManageTokens() {
    }

    /** 122 random bits, as 32 hex characters. */
    static String generate() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** Lowercase hex SHA-256 (64 characters). */
    public static String hash(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every JVM", e);
        }
    }

    /**
     * Constant-time check, so response timing reveals nothing about the stored token.
     * Stored values of 64 characters are hashes; shorter ones are plain tokens written
     * before hashing was introduced (32 hex characters), still accepted.
     */
    public static boolean matches(String stored, String presented) {
        if (stored == null) {
            return true; // links created before manage tokens existed
        }
        if (presented == null) {
            return false;
        }
        String expected = stored.length() == HASH_LENGTH ? hash(presented) : presented;
        return MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }
}
