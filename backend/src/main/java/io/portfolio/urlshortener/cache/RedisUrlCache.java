package io.portfolio.urlshortener.cache;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.portfolio.urlshortener.contracts.UrlCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Redis-backed {@link UrlCache} (ADR-004). Keys: {@code url:{code}} for
 * mappings, {@code lock:url:{code}} for the stampede lock
 * ({@code SET NX PX 2000}). Unknown codes are cached as {@code __NOT_FOUND__} for 60 s.
 *
 * <p><b>Degrade, never fail</b>: every Redis {@link RuntimeException}
 * is swallowed — reads become {@code Miss}, writes become no-ops,
 * {@code tryLock} grants (Redis down = no stampede gate, callers fall through
 * to the database). Each one increments {@code cache.errors{source=redis}}.
 *
 * <p><b>Writes lost in an outage:</b> if an edit cannot reach Redis, the old destination would
 * still be there when Redis comes back, and stay for up to a day. The codes of failed writes are
 * therefore remembered and their entries deleted as soon as Redis answers again.
 *
 * <p><b>Known limitation:</b> {@code unlock} is a plain best-effort DELETE with
 * no fencing token — a holder that outlives the 2s lock TTL can delete a lock
 * that has since been re-granted to another caller. Acceptable here: the lock
 * only bounds duplicate database loads, it guards no invariant.
 */
@Component
@Primary
public class RedisUrlCache implements UrlCache {

    static final String NEGATIVE_SENTINEL = "__NOT_FOUND__";
    static final Duration NEGATIVE_TTL = Duration.ofSeconds(60);
    static final Duration LOCK_TTL = Duration.ofMillis(2000);
    static final String KEY_PREFIX = "url:";
    static final String LOCK_PREFIX = "lock:url:";
    static final int MAX_UNSYNCED = 10_000;
    private static final String BREAKER_NAME = "redis-cache";

    private static final Logger log = LoggerFactory.getLogger(RedisUrlCache.class);

    private final StringRedisTemplate redis;
    private final CircuitBreaker circuitBreaker;
    private final MeterRegistry meterRegistry;
    private final Counter hits;
    private final Counter misses;
    private final Counter negativeHits;
    private final Counter errors;
    /** Codes whose cached entry may be out of date because a write could not reach Redis. */
    private final Set<String> unsynced = ConcurrentHashMap.newKeySet();

    public RedisUrlCache(StringRedisTemplate redis, CircuitBreakerRegistry circuitBreakerRegistry, MeterRegistry meterRegistry) {
        this.redis = redis;
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(BREAKER_NAME);
        this.meterRegistry = meterRegistry;
        // Metric names: lowercase, dot-separated; never a short code as a label.
        this.hits = Counter.builder("cache.hits").tag("source", "redis").register(meterRegistry);
        this.misses = Counter.builder("cache.misses").tag("source", "redis").register(meterRegistry);
        this.negativeHits = Counter.builder("cache.negative.hits").tag("source", "redis").register(meterRegistry);
        this.errors = Counter.builder("cache.errors").tag("source", "redis").register(meterRegistry);
    }

    @Override
    public CacheResult get(String shortCode) {
        return call("get", () -> {
            String value = redis.opsForValue().get(KEY_PREFIX + shortCode);
            if (value == null) {
                misses.increment();
                return new Miss();
            }
            if (NEGATIVE_SENTINEL.equals(value)) {
                negativeHits.increment();
                return new NegativeHit();
            }
            hits.increment();
            return new Hit(value);
        }, new Miss());
    }

    @Override
    public void put(String shortCode, String longUrl, Duration ttl) {
        overwrite(shortCode, longUrl, ttl);
    }

    @Override
    public void putNegative(String shortCode) {
        overwrite(shortCode, NEGATIVE_SENTINEL, NEGATIVE_TTL);
    }

    @Override
    public void putIfAbsent(String shortCode, String longUrl, Duration ttl) {
        call("putIfAbsent", () -> redis.opsForValue().setIfAbsent(KEY_PREFIX + shortCode, longUrl, ttl), false);
    }

    @Override
    public void putNegativeIfAbsent(String shortCode) {
        call("putNegativeIfAbsent",
                () -> redis.opsForValue().setIfAbsent(KEY_PREFIX + shortCode, NEGATIVE_SENTINEL, NEGATIVE_TTL), false);
    }

    private void overwrite(String shortCode, String value, Duration ttl) {
        boolean stored = call("put", () -> {
            redis.opsForValue().set(KEY_PREFIX + shortCode, value, ttl);
            return true;
        }, false);
        if (stored) {
            unsynced.remove(shortCode);
        } else if (unsynced.size() < MAX_UNSYNCED) {
            unsynced.add(shortCode);
        }
    }

    /** Deletes entries whose last write was lost, once Redis answers again. */
    @Scheduled(fixedDelay = 1000)
    void repairUnsynced() {
        for (String shortCode : unsynced) {
            boolean deleted = call("repair", () -> {
                redis.delete(KEY_PREFIX + shortCode);
                return true;
            }, false);
            if (!deleted) {
                return; // still down: try again on the next run
            }
            unsynced.remove(shortCode);
        }
    }

    @Override
    public boolean tryLock(String shortCode) {
        // If Redis is down there is no stampede gate: grant, so the caller goes to the database.
        return call("tryLock",
                () -> Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(LOCK_PREFIX + shortCode, "1", LOCK_TTL)), true);
    }

    @Override
    public void unlock(String shortCode) {
        call("unlock", () -> redis.delete(LOCK_PREFIX + shortCode), false);
    }

    /** Runs one Redis operation behind the breaker; any failure becomes {@code fallback}. */
    private <T> T call(String operation, Supplier<T> redisCall, T fallback) {
        try {
            return circuitBreaker.executeSupplier(redisCall);
        } catch (CallNotPermittedException e) {
            countFallback();
            return fallback;
        } catch (RuntimeException e) {
            countFallback();
            errors.increment();
            log.warn("redis cache {} failed, continuing without the cache: {}", operation, e.toString());
            return fallback;
        }
    }

    private void countFallback() {
        meterRegistry.counter("resilience.fallback.total", "breaker", BREAKER_NAME, "outcome", "fallback").increment();
    }
}
