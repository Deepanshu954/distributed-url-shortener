package io.portfolio.urlshortener.shortener;

import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.contracts.stubs.MapUrlCache;
import io.portfolio.urlshortener.contracts.stubs.SingleShardRouter;
import io.portfolio.urlshortener.shortener.dto.CreateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UpdateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UrlResponse;
import io.portfolio.urlshortener.shortener.entity.IdempotencyKey;
import io.portfolio.urlshortener.shortener.entity.Url;
import io.portfolio.urlshortener.shortener.repository.IdempotencyKeyRepository;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import io.portfolio.urlshortener.shortener.service.IdempotencyGuard;
import io.portfolio.urlshortener.shortener.service.LinkCache;
import io.portfolio.urlshortener.shortener.service.ManageTokens;
import io.portfolio.urlshortener.shortener.service.RedirectService;
import io.portfolio.urlshortener.shortener.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** Links must not be lost, duplicated, swapped or served stale. Runs against a real database (H2). */
@SpringBootTest
class LinkIntegrityTest {

    private static final long NOW = System.currentTimeMillis();

    @Autowired
    private UrlRepository urls;
    @Autowired
    private IdempotencyKeyRepository keys;

    private final MapUrlCache cache = new MapUrlCache();

    /** A service instance of its own, as if it ran on another node. */
    private UrlService node(SnowflakeIdGenerator ids, ShardRouter router) {
        return new UrlService(ids, new UrlValidator(), urls, new IdempotencyGuard(router, keys, urls), router,
                mock(EventPublisher.class), new LinkCache(cache), "https://sho.rt", 7);
    }

    /** One generator per node number for the whole test class, as in one running node. */
    private static final Map<Integer, SnowflakeIdGenerator> GENERATORS = new ConcurrentHashMap<>();

    private UrlService node(int nodeId) {
        return node(GENERATORS.computeIfAbsent(nodeId, SnowflakeIdGenerator::new), new SingleShardRouter());
    }

    private static CreateUrlRequest to(String url) {
        return new CreateUrlRequest(url, null, null, null);
    }

    @Test
    void twoNodesWithTheSameNodeIdNeverOverwriteEachOther() {
        // Same node number, same clock: both generators produce the same IDs.
        UrlService a = node(new SnowflakeIdGenerator(7, () -> NOW), new SingleShardRouter());
        UrlService b = node(new SnowflakeIdGenerator(7, () -> NOW), new SingleShardRouter());

        UrlResponse first = a.create(to("https://first.example/"), null, "r").url();
        UrlResponse second = b.create(to("https://second.example/"), null, "r").url();

        assertThat(second.shortCode()).isNotEqualTo(first.shortCode());
        Url stored = urls.findByShortCode(first.shortCode()).orElseThrow();
        assertThat(stored.getLongUrl()).isEqualTo("https://first.example/");
        assertThat(ManageTokens.matches(stored.getManageToken(), first.manageToken())).isTrue();
        assertThat(urls.findByShortCode(second.shortCode()).orElseThrow().getLongUrl()).isEqualTo("https://second.example/");
    }

    @Test
    void parallelRetriesWithOneKeyCreateOneLink() throws Exception {
        String key = "parallel-" + UUID.randomUUID();
        List<UrlService> nodes = List.of(node(1), node(2), node(3), node(4));
        List<UrlService.CreationResult> results = inParallel(12, i ->
                () -> nodes.get(i % nodes.size()).create(to("https://example.com/once"), key, "r"));

        assertThat(results.stream().map(r -> r.url().shortCode()).collect(Collectors.toSet())).hasSize(1);
        assertThat(results.stream().filter(r -> !r.replayed())).hasSize(1);
        assertThat(results.stream().filter(r -> r.url().manageToken() != null)).hasSize(1);
    }

    /** The key's holder lost its ID to another node's link and has not moved to a new one yet. */
    @Test
    void aRetryNeverGetsAnotherNodesLink() {
        String key = "collision-" + UUID.randomUUID();
        UrlResponse other = node(1).create(to("https://other.example/"), null, "r").url();
        Url stored = urls.findByShortCode(other.shortCode()).orElseThrow();
        keys.save(new IdempotencyKey(key, stored.getShortCode(), stored.getId(), null, Instant.now()));

        assertThatThrownBy(() -> node(2).create(to("https://mine.example/"), key, "r"))
                .isInstanceOfSatisfying(IdempotencyConflictException.class, e -> assertThat(e.isRetryable()).isTrue());
    }

    @Test
    void parallelRequestsForOneAliasGiveItToOneOfThem() throws Exception {
        String alias = "alias-" + UUID.randomUUID().toString().substring(0, 8);
        List<Object> results = inParallel(8, i -> () -> {
            try {
                return node(i).create(new CreateUrlRequest("https://example.com/" + i, alias, null, null), null, "r").url().longUrl();
            } catch (AliasConflictException e) {
                return e;
            }
        });
        assertThat(results.stream().filter(String.class::isInstance)).singleElement()
                .isEqualTo(urls.findByShortCode(alias).orElseThrow().getLongUrl());
    }

    @Test
    void aKeyCannotBeReusedForAnotherRequest() {
        String key = "reuse-" + UUID.randomUUID();
        UrlService service = node(1);
        service.create(to("https://example.com/a"), key, "r");
        assertThatThrownBy(() -> service.create(to("https://example.com/b"), key, "r"))
                .isInstanceOfSatisfying(IdempotencyConflictException.class, e -> assertThat(e.isRetryable()).isFalse());
        assertThatThrownBy(() -> service.create(to("https://example.com/a"), "k".repeat(129), "r")).isInstanceOf(ValidationException.class);
    }

    @Test
    void aKeyIsFreeAgainWhenTheAliasWasTaken() {
        String alias = "taken-" + UUID.randomUUID().toString().substring(0, 8);
        String key = "retry-" + UUID.randomUUID();
        UrlService service = node(1);
        service.create(new CreateUrlRequest("https://example.com/owner", alias, null, null), null, "r");
        CreateUrlRequest wanted = new CreateUrlRequest("https://example.com/late", alias, null, null);
        assertThatThrownBy(() -> service.create(wanted, key, "r")).isInstanceOf(AliasConflictException.class);
        assertThat(keys.findById(key)).isEmpty();
    }

    /** The node that reserved the key died before it wrote the link. */
    @Test
    void anAbandonedReservationIsTakenOver() {
        String key = "abandoned-" + UUID.randomUUID();
        CreateUrlRequest request = to("https://example.com/abandoned");
        UrlService service = node(1);

        keys.save(new IdempotencyKey(key, "neverMade", 42L, null, Instant.now()));
        assertThatThrownBy(() -> service.create(request, key, "r")) // could still be running
                .isInstanceOfSatisfying(IdempotencyConflictException.class, e -> assertThat(e.isRetryable()).isTrue());

        keys.deleteById(key);
        keys.save(new IdempotencyKey(key, "neverMade", 42L, null, Instant.now().minusSeconds(11)));
        UrlService.CreationResult created = service.create(request, key, "r");
        assertThat(created.replayed()).isFalse();
        assertThat(service.create(request, key, "r").url().shortCode()).isEqualTo(created.url().shortCode());
    }

    /** A redirect reads the old destination, then an edit finishes, then the redirect fills the cache. */
    @Test
    void aSlowReaderCannotPutTheOldDestinationBack() {
        UrlService service = node(1);
        UrlResponse link = service.create(to("https://old.example/"), null, "r").url();
        cache.values.clear();
        SingleShardRouter interrupted = new SingleShardRouter() {
            @Override
            public <T> T executeRead(String key, Supplier<T> operation) {
                T old = super.executeRead(key, operation);
                service.update(link.shortCode(), new UpdateUrlRequest("https://new.example/", null, null), link.manageToken(), "r");
                return old;
            }
        };
        new RedirectService(new LinkCache(cache), interrupted, urls, mock(EventPublisher.class)).resolve(link.shortCode());

        assertThat(cache.values).containsEntry(link.shortCode(), "https://new.example/");
    }

    @Test
    void cachedEntriesEndWithTheirLink() {
        UrlService service = node(1);
        for (int i = 0; i < 100; i++) {
            UrlResponse link = service.create(new CreateUrlRequest("https://example.com/", null, null, 36_000L), null, "r").url();
            assertThat(cache.ttls.get(link.shortCode())).isLessThanOrEqualTo(Duration.ofHours(10));
        }
    }

    @Test
    void aLaggingReplicaDoesNotHideAWriteFromItsOwner() {
        SingleShardRouter neverCatchesUp = new SingleShardRouter() {
            @Override
            public <T> T executeRead(String key, Supplier<T> operation) {
                throw new AssertionError("asked a replica");
            }
        };
        UrlService service = node(new SnowflakeIdGenerator(5), neverCatchesUp);
        String key = "lag-" + UUID.randomUUID();
        UrlResponse link = service.create(to("https://old.example/"), key, "r").url();

        assertThat(service.create(to("https://old.example/"), key, "r").url().shortCode()).isEqualTo(link.shortCode());
        service.update(link.shortCode(), new UpdateUrlRequest("https://new.example/", null, null), link.manageToken(), "r");
        assertThat(service.get(link.shortCode()).longUrl()).isEqualTo("https://new.example/");
    }

    private interface Task<T> {
        Callable<T> forIndex(int i);
    }

    private static <T> List<T> inParallel(int count, Task<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Callable<T>> calls = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                calls.add(task.forIndex(i));
            }
            List<T> results = new ArrayList<>();
            for (Future<T> f : pool.invokeAll(calls)) {
                results.add(f.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
