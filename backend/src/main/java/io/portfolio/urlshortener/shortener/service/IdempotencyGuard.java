package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.shortener.IdempotencyConflictException;
import io.portfolio.urlshortener.shortener.ValidationException;
import io.portfolio.urlshortener.shortener.dto.CreateUrlRequest;
import io.portfolio.urlshortener.shortener.entity.IdempotencyKey;
import io.portfolio.urlshortener.shortener.entity.Url;
import io.portfolio.urlshortener.shortener.repository.IdempotencyKeyRepository;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Makes "create a link" safe to retry. The key is reserved <b>before</b> the link is written, by
 * an INSERT that only one request can win; the others wait for the winner's link and return it.
 *
 * <p>Key and link usually live on different shards, so no transaction covers both. If the winner
 * dies between the two writes, the reservation has no link; after {@link #ABANDONED_AFTER} the
 * next retry takes it over. Everything here reads the primary: a replica may not have the key yet.
 */
@Component
public class IdempotencyGuard {

    /** Within this window the same key returns the first result; after it, the key is free again. */
    static final Duration WINDOW = Duration.ofHours(24);
    static final Duration ABANDONED_AFTER = Duration.ofSeconds(10);
    static final int MAX_KEY_LENGTH = 128;
    private static final int MAX_CHECKS = 20;
    private static final long CHECK_DELAY_MS = 50;

    private final ShardRouter router;
    private final IdempotencyKeyRepository keys;
    private final UrlRepository urls;

    public IdempotencyGuard(ShardRouter router, IdempotencyKeyRepository keys, UrlRepository urls) {
        this.router = router;
        this.keys = keys;
        this.urls = urls;
    }

    /**
     * Reserves {@code key} for the link the caller is about to create.
     *
     * @return empty if the caller won and must create the link; otherwise the link an earlier
     *         request with this key created
     * @throws IdempotencyConflictException if the key was used for a different request, or the
     *         request that holds it is still running
     */
    Optional<Url> reserve(String key, CreateUrlRequest request, String shortCode, long linkId, Instant now) {
        if (key.length() > MAX_KEY_LENGTH) {
            throw new ValidationException("Idempotency-Key must be at most " + MAX_KEY_LENGTH + " characters");
        }
        String hash = requestHash(request);
        for (int check = 0; check < MAX_CHECKS; check++) {
            Optional<IdempotencyKey> held = router.executeReadPrimary(key, () -> keys.findById(key));
            if (held.isEmpty()) {
                if (insert(new IdempotencyKey(key, shortCode, linkId, hash, now))) {
                    return Optional.empty();
                }
                continue; // another request won the insert: look again
            }
            IdempotencyKey k = held.get();
            boolean outsideWindow = k.getCreatedAt().isBefore(now.minus(WINDOW));
            if (!outsideWindow) {
                if (k.getRequestHash() != null && !k.getRequestHash().equals(hash)) {
                    throw IdempotencyConflictException.differentRequest();
                }
                Optional<Url> link = linkOf(k);
                if (link.isPresent()) {
                    return link;
                }
            }
            if (outsideWindow || k.getCreatedAt().isBefore(now.minus(ABANDONED_AFTER))) {
                if (router.executeWrite(key, () -> keys.takeOver(key, k.getCreatedAt(), shortCode, linkId, hash, now)) == 1) {
                    return Optional.empty();
                }
                continue;
            }
            pause();
        }
        throw IdempotencyConflictException.stillRunning();
    }

    /** The link got another ID and code after an ID collision. */
    void move(String key, long oldId, String newCode, long newId) {
        router.executeWrite(key, () -> keys.move(key, oldId, newCode, newId));
    }

    /** The link was definitely not created (e.g. the alias is taken): let the client reuse the key. */
    void release(String key, long linkId) {
        router.executeWrite(key, () -> keys.release(key, linkId));
    }

    private boolean insert(IdempotencyKey reservation) {
        try {
            router.executeWrite(reservation.getId(), () -> keys.save(reservation));
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }

    /**
     * The link this key was reserved for, if it exists yet. ID and code are not enough: another
     * node with the same NODE_ID may have stored its own link under them just before the holder of
     * this key, which will then move to a new ID. The creation time tells the two apart.
     */
    private Optional<Url> linkOf(IdempotencyKey k) {
        return router.executeReadPrimary(k.getShortCode(), () -> urls.findByShortCode(k.getShortCode()))
                .filter(url -> k.getLinkId() == null // reserved before link_id existed
                        || (k.getLinkId().equals(url.getId()) && k.getCreatedAt().equals(url.getCreatedAt())));
    }

    static String requestHash(CreateUrlRequest r) {
        return ManageTokens.hash(r.longUrl() + "\n" + r.customAlias() + "\n" + r.expiresAt() + "\n" + r.ttlSeconds());
    }

    private static void pause() {
        try {
            Thread.sleep(CHECK_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw IdempotencyConflictException.stillRunning();
        }
    }
}
