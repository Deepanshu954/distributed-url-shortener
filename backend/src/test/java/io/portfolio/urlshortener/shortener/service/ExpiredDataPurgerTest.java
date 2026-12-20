package io.portfolio.urlshortener.shortener.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.shortener.repository.IdempotencyKeyRepository;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExpiredDataPurgerTest {

    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

    private final ShardRouter router = mock(ShardRouter.class);
    private final UrlRepository urls = mock(UrlRepository.class);
    private final IdempotencyKeyRepository keys = mock(IdempotencyKeyRepository.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<String> shardsVisited = new ArrayList<>();

    private ExpiredDataPurger purger(List<String> shards) {
        when(router.shards()).thenReturn(shards);
        return new ExpiredDataPurger(router, urls, keys, Duration.ofDays(1), meters,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void deletesExpiredLinksAfterTheGraceAndKeysAfterTheReplayWindowOnEveryShard() {
        when(router.executeWriteOnShard(anyString(), any())).thenAnswer(inv -> {
            shardsVisited.add(inv.getArgument(0));
            return ((Supplier<?>) inv.getArgument(1)).get();
        });
        when(urls.deleteExpiredBefore(any())).thenReturn(3);
        when(keys.deleteCreatedBefore(any())).thenReturn(5);

        purger(List.of("shard1", "shard2")).purge();

        verify(urls, org.mockito.Mockito.times(2)).deleteExpiredBefore(NOW.minus(Duration.ofDays(1)));
        verify(keys, org.mockito.Mockito.times(2)).deleteCreatedBefore(NOW.minus(Duration.ofHours(24)));
        assertThat(shardsVisited).containsExactly("shard1", "shard1", "shard2", "shard2");
        assertThat(meters.counter("maintenance.purged.total", "table", "links").count()).isEqualTo(6);
        assertThat(meters.counter("maintenance.purged.total", "table", "idempotency_keys").count()).isEqualTo(10);
    }

    @Test
    void anUnavailableShardDoesNotStopTheOthers() {
        when(router.executeWriteOnShard(anyString(), any())).thenAnswer(inv -> {
            if ("shard1".equals(inv.getArgument(0))) throw new IllegalStateException("shard1 down");
            shardsVisited.add(inv.getArgument(0));
            return ((Supplier<?>) inv.getArgument(1)).get();
        });

        purger(List.of("shard1", "shard2")).purge();

        assertThat(shardsVisited).containsExactly("shard2", "shard2");
    }
}
