package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.contracts.UrlCache;
import io.portfolio.urlshortener.contracts.UrlCache.CacheResult;
import io.portfolio.urlshortener.shortener.entity.Url;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What goes into the cache, for how long, and who may overwrite whom (ADR-004).
 *
 * <ul>
 *   <li><b>Writes overwrite.</b> After a create, update or delete the new value replaces whatever
 *       is cached. Evicting instead would send the next redirect to a replica, which may not have
 *       the write yet.</li>
 *   <li><b>Reads only fill a gap.</b> A redirect that loaded the link from the database stores it
 *       only if nothing is cached. Its value may already be old: if an edit finished in the
 *       meantime, the edit's value must win.</li>
 * </ul>
 */
@Component
public class LinkCache {

    static final Duration MAX_TTL = Duration.ofHours(24);

    private final UrlCache cache;

    public LinkCache(UrlCache cache) {
        this.cache = cache;
    }

    CacheResult get(String shortCode) {
        return cache.get(shortCode);
    }

    boolean tryLock(String shortCode) {
        return cache.tryLock(shortCode);
    }

    void unlock(String shortCode) {
        cache.unlock(shortCode);
    }

    /** After a create or update. */
    void write(Url url) {
        Instant now = Instant.now();
        if (url.isExpired(now)) {
            cache.putNegative(url.getShortCode());
        } else {
            cache.put(url.getShortCode(), url.getLongUrl(), ttl(url, now));
        }
    }

    /** After a delete. Not an eviction: a lagging replica could still serve the deleted link. */
    void writeDeleted(String shortCode) {
        cache.putNegative(shortCode);
    }

    /** After a database read on a cache miss. */
    void fill(Url url, Instant now) {
        cache.putIfAbsent(url.getShortCode(), url.getLongUrl(), ttl(url, now));
    }

    /** After a database read that found nothing. */
    void fillMissing(String shortCode) {
        cache.putNegativeIfAbsent(shortCode);
    }

    /**
     * Up to 24 h, with ±10% jitter so links cached together do not expire together, but never
     * longer than the link itself lives: a cache hit is served without checking the expiry.
     */
    static Duration ttl(Url url, Instant now) {
        double jitter = ThreadLocalRandom.current().nextDouble(0.9, 1.1);
        Duration ttl = Duration.ofMillis((long) (MAX_TTL.toMillis() * jitter));
        if (url.getExpiresAt() == null) {
            return ttl;
        }
        Duration remaining = Duration.between(now, url.getExpiresAt());
        Duration capped = remaining.compareTo(ttl) < 0 ? remaining : ttl;
        return capped.toMillis() > 0 ? capped : Duration.ofMillis(1);
    }
}
