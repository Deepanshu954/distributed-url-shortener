package io.portfolio.urlshortener.shortener.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.shortener.repository.IdempotencyKeyRepository;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Deletes data nobody can use any more, on every shard, so tables and their
 * indexes stop growing without bound:
 * <ul>
 *   <li>links that expired more than {@code app.maintenance.expired-link-grace} ago
 *       (they already answer 404; the grace period keeps them around briefly for
 *       support questions);</li>
 *   <li>idempotency keys older than the 24-hour replay window.</li>
 * </ul>
 *
 * <p>Each delete is one statement per shard, backed by an index on the timestamp
 * column. Several app nodes may run it at the same time; the deletes are
 * idempotent, so that only costs duplicate work (a lock such as ShedLock would
 * make it run once). At very large volumes the deletes would be batched.
 */
@Component
@ConditionalOnProperty(prefix = "app.maintenance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ExpiredDataPurger {

    static final String METRIC = "maintenance.purged.total";
    private static final Logger log = LoggerFactory.getLogger(ExpiredDataPurger.class);

    private final ShardRouter router;
    private final UrlRepository urls;
    private final IdempotencyKeyRepository idempotencyKeys;
    private final Duration expiredLinkGrace;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    @Autowired
    public ExpiredDataPurger(ShardRouter router,
                             UrlRepository urls,
                             IdempotencyKeyRepository idempotencyKeys,
                             MeterRegistry meterRegistry,
                             @Value("${app.maintenance.expired-link-grace:P1D}") Duration expiredLinkGrace) {
        this(router, urls, idempotencyKeys, expiredLinkGrace, meterRegistry, Clock.systemUTC());
    }

    ExpiredDataPurger(ShardRouter router, UrlRepository urls, IdempotencyKeyRepository idempotencyKeys,
                      Duration expiredLinkGrace, MeterRegistry meterRegistry, Clock clock) {
        this.router = router;
        this.urls = urls;
        this.idempotencyKeys = idempotencyKeys;
        this.expiredLinkGrace = expiredLinkGrace;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @Scheduled(initialDelayString = "${app.maintenance.initial-delay:PT5M}",
               fixedDelayString = "${app.maintenance.interval:PT1H}")
    public void purge() {
        Instant now = clock.instant();
        Instant linkCutoff = now.minus(expiredLinkGrace);
        Instant keyCutoff = now.minus(UrlService.IDEMPOTENCY_WINDOW);
        for (String shard : router.shards()) {
            try {
                int links = router.executeWriteOnShard(shard, () -> urls.deleteExpiredBefore(linkCutoff));
                int keys = router.executeWriteOnShard(shard, () -> idempotencyKeys.deleteCreatedBefore(keyCutoff));
                meterRegistry.counter(METRIC, "table", "links").increment(links);
                meterRegistry.counter(METRIC, "table", "idempotency_keys").increment(keys);
                if (links > 0 || keys > 0) {
                    log.info("purged {} expired links and {} idempotency keys on {}", links, keys, shard);
                }
            } catch (RuntimeException e) {
                // One unavailable shard must not stop the others; the next run retries it.
                log.warn("purge skipped shard {}: {}", shard, e.toString());
            }
        }
    }
}
