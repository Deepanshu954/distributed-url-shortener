package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.contracts.UrlCache.CacheResult;
import io.portfolio.urlshortener.contracts.UrlCache.Hit;
import io.portfolio.urlshortener.contracts.UrlCache.NegativeHit;
import io.portfolio.urlshortener.shortener.InfraUnavailableException;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.entity.Url;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;

/** The hot path: short code → destination, cache first, one database loader per missing key. */
@Service
public class RedirectService {

    static final int NON_HOLDER_RETRIES = 3;
    static final long RETRY_DELAY_MS = 50;

    private final LinkCache cache;
    private final ShardRouter router;
    private final UrlRepository urls;
    private final EventPublisher publisher;

    public RedirectService(LinkCache cache, ShardRouter router, UrlRepository urls, EventPublisher publisher) {
        this.cache = cache;
        this.router = router;
        this.urls = urls;
        this.publisher = publisher;
    }

    /** Resolves the code and records a click (asynchronously). */
    public String follow(String shortCode, String referrer, String userAgent, String requestId) {
        String longUrl = resolve(shortCode);
        publisher.publishClick(ClickEvent.of(shortCode, referrer, userAgent, requestId));
        return longUrl;
    }

    /** Resolves the code without counting a click (HEAD requests, link previews). */
    public String resolve(String shortCode) {
        String cached = cachedOrNull(shortCode);
        if (cached != null) {
            return cached;
        }
        if (cache.tryLock(shortCode)) {
            try {
                return loadAndFill(shortCode);
            } finally {
                cache.unlock(shortCode);
            }
        }
        return awaitHolderOrLoad(shortCode);
    }

    /** @return the cached destination, or null on a miss; throws if the code is known not to exist */
    private String cachedOrNull(String shortCode) {
        CacheResult cached = cache.get(shortCode);
        if (cached instanceof NegativeHit) {
            throw new NotFoundException(shortCode);
        }
        return cached instanceof Hit hit ? hit.longUrl() : null;
    }

    private String loadAndFill(String shortCode) {
        Url url = load(shortCode);
        Instant now = Instant.now();
        if (url == null || url.isExpired(now)) {
            cache.fillMissing(shortCode);
            throw new NotFoundException(shortCode);
        }
        cache.fill(url, now);
        return url.getLongUrl();
    }

    /** Someone else is loading this key: wait briefly for the result instead of querying as well. */
    private String awaitHolderOrLoad(String shortCode) {
        for (int attempt = 0; attempt < NON_HOLDER_RETRIES && pause(); attempt++) {
            String cached = cachedOrNull(shortCode);
            if (cached != null) {
                return cached;
            }
        }
        Url url = load(shortCode);
        if (url == null || url.isExpired(Instant.now())) {
            throw new NotFoundException(shortCode);
        }
        return url.getLongUrl();
    }

    private Url load(String shortCode) {
        try {
            return router.executeRead(shortCode, () -> urls.findByShortCode(shortCode)).orElse(null);
        } catch (RuntimeException e) {
            throw new InfraUnavailableException("link storage unavailable", e);
        }
    }

    private static boolean pause() {
        try {
            Thread.sleep(RETRY_DELAY_MS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
