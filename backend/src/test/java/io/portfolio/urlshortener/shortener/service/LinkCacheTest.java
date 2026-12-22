package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.shortener.entity.Url;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LinkCacheTest {

    private static final Instant NOW = Instant.parse("2026-12-22T00:00:00Z");

    private static Url expiringIn(Duration lifetime) {
        return new Url(1L, "abc1234", "https://example.com", null, NOW, lifetime == null ? null : NOW.plus(lifetime), false);
    }

    /** A cache hit is served without checking the expiry, so jitter must never extend a link's life. */
    @Test
    void anEntryNeverOutlivesItsLink() {
        for (Duration life : new Duration[]{Duration.ofMillis(5), Duration.ofHours(10), Duration.ofHours(23), Duration.ofHours(25)}) {
            for (int i = 0; i < 500; i++) {
                assertThat(LinkCache.ttl(expiringIn(life), NOW)).isPositive().isLessThanOrEqualTo(life);
            }
        }
    }

    @Test
    void linksWithoutExpiryGet24HoursPlusOrMinusTenPercent() {
        for (int i = 0; i < 500; i++) {
            assertThat(LinkCache.ttl(expiringIn(null), NOW)).isBetween(Duration.ofMinutes(1295), Duration.ofMinutes(1585));
        }
    }
}
