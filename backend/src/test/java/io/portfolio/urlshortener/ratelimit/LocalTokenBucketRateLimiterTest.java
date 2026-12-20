package io.portfolio.urlshortener.ratelimit;

import io.portfolio.urlshortener.contracts.RateLimiter.RateLimitResult;
import io.portfolio.urlshortener.ratelimit.RateLimitProperties.LimiterConfig;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocalTokenBucketRateLimiterTest {

    /** Mutable clock so tests can advance time deterministically. */
    private static final class TestClock extends Clock {
        long millis = 1_700_000_000_000L;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(millis); }
    }

    private final TestClock clock = new TestClock();

    private LocalTokenBucketRateLimiter limiter(int capacity, int refillPerMinute) {
        return new LocalTokenBucketRateLimiter(
                new RateLimitProperties(true, Map.of("write", new LimiterConfig(capacity, refillPerMinute, false))),
                clock);
    }

    @Test
    void allowsBurstUpToCapacityThenDeniesWithRetryAfter() {
        LocalTokenBucketRateLimiter limiter = limiter(3, 60); // 1 token/second

        for (int i = 0; i < 3; i++) {
            assertThat(limiter.check("ip:1", "write").allowed()).isTrue();
        }
        RateLimitResult denied = limiter.check("ip:1", "write");

        assertThat(denied.allowed()).isFalse();
        assertThat(denied.storeUnavailable()).isFalse(); // a real decision → 429, not 503
        assertThat(denied.retryAfterMillis()).isEqualTo(1000);
    }

    @Test
    void refillsOverTime() {
        LocalTokenBucketRateLimiter limiter = limiter(1, 60);
        assertThat(limiter.check("ip:1", "write").allowed()).isTrue();
        assertThat(limiter.check("ip:1", "write").allowed()).isFalse();

        clock.millis += 1000;

        assertThat(limiter.check("ip:1", "write").allowed()).isTrue();
    }

    @Test
    void bucketsAreIndependentPerKey() {
        LocalTokenBucketRateLimiter limiter = limiter(1, 60);
        assertThat(limiter.check("ip:1", "write").allowed()).isTrue();

        assertThat(limiter.check("ip:2", "write").allowed()).isTrue();
    }

    @Test
    void unknownLimiterFailsClosed() {
        RateLimitResult result = limiter(1, 60).check("ip:1", "mystery");

        assertThat(result.allowed()).isFalse();
        assertThat(result.storeUnavailable()).isTrue();
    }
}
