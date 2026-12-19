package io.portfolio.urlshortener.ratelimit;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import io.portfolio.urlshortener.contracts.RateLimiter;
import io.portfolio.urlshortener.ratelimit.RateLimitProperties.LimiterConfig;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

/**
 * Per-instance token bucket: the same algorithm as {@code lua/token_bucket.lua},
 * held in process memory instead of Redis.
 *
 * <p>Used by {@link RedisTokenBucketRateLimiter} as its degraded mode when Redis
 * is unreachable and {@code ratelimit.local-fallback=true}: limits are then
 * enforced per instance rather than cluster-wide, which still protects a
 * single-node deployment (e.g. a free-tier host with no Redis) instead of
 * rejecting every write with 503.
 *
 * <p>Idle buckets are evicted, so memory is bounded by the number of active
 * clients rather than every client ever seen.
 */
public class LocalTokenBucketRateLimiter implements RateLimiter {

    static final Duration IDLE_EXPIRY = Duration.ofMinutes(10);
    static final long MAX_BUCKETS = 100_000;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final Cache<String, Bucket> buckets = CacheBuilder.newBuilder()
            .expireAfterAccess(IDLE_EXPIRY)
            .maximumSize(MAX_BUCKETS)
            .build();

    public LocalTokenBucketRateLimiter(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public RateLimitResult check(String key, String limiterName) {
        LimiterConfig config = properties.forName(limiterName).orElse(null);
        if (config == null) {
            return RateLimitResult.failClosed();
        }
        long retryAfterMs = bucketFor(key, config).tryConsume(config, clock.millis());
        return retryAfterMs == 0 ? RateLimitResult.allowedResult() : RateLimitResult.denied(retryAfterMs);
    }

    private Bucket bucketFor(String key, LimiterConfig config) {
        try {
            return buckets.get(key, () -> new Bucket(config.capacity(), clock.millis()));
        } catch (ExecutionException e) {
            throw new IllegalStateException("cannot create rate-limit bucket", e);
        }
    }

    /** One client's bucket. Synchronized: buckets are per key, so contention is per client. */
    static final class Bucket {
        private double tokens;
        private long lastRefillMs;

        Bucket(double tokens, long nowMs) {
            this.tokens = tokens;
            this.lastRefillMs = nowMs;
        }

        /** @return 0 if a token was taken, otherwise milliseconds until one is available. */
        synchronized long tryConsume(LimiterConfig config, long nowMs) {
            double refillPerMs = config.refillPerMillisecond();
            long elapsed = Math.max(0, nowMs - lastRefillMs);
            tokens = Math.min(config.capacity(), tokens + elapsed * refillPerMs);
            lastRefillMs = nowMs;
            if (tokens >= 1) {
                tokens -= 1;
                return 0;
            }
            return (long) Math.ceil((1 - tokens) / refillPerMs);
        }
    }
}
