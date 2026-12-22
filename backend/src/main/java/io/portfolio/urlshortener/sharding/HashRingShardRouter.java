package io.portfolio.urlshortener.sharding;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.portfolio.urlshortener.contracts.ShardRouter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

import java.util.List;
import java.util.function.Supplier;

/**
 * {@link ShardRouter} over a consistent-hash ring (ADR-002): the ring picks the owning
 * shard, {@link ShardContext} steers {@link RoutingDataSource} to that
 * shard's primary (writes) or replica (reads).
 *
 * <p><b>Replica fallback:</b> a read tries the replica and, if the replica cannot be reached or
 * its breaker is open, runs once more on the primary. Any other exception is a
 * business error and propagates untouched, with no fallback.
 *
 * <p><b>One breaker per database, not per shard</b> ({@code shard-<name>-primary} and
 * {@code shard-<name>-replica}). With a shared breaker, a dead replica fails half of all calls
 * (replica fails, primary succeeds), which is enough to open it and cut off the healthy primary.
 *
 * <p><b>Only database trouble counts as a failure.</b> "Link not found" and "wrong manage token"
 * are thrown inside the routed operation too; if they counted, a client could open the breaker by
 * sending bad requests.
 *
 * <p>The routing context is cleared in {@code finally}, so the router stays
 * usable after a supplier throws (certified by ShardRouterContractTest).
 *
 * <p>Active when {@code app.sharding.enabled=true}; otherwise {@code SingleShardRouter} is used.
 *
 * <p>Metric: {@code shard.route.total} tagged {@code shard=<name>},
 * {@code outcome=primary|replica|replica_fallback} (allowed labels only —
 * never key values). Counted once per completed routed operation.
 */
@Component
@Primary
@ConditionalOnProperty(prefix = "app.sharding", name = "enabled", havingValue = "true")
public class HashRingShardRouter implements ShardRouter {

    static final String ROUTE_METRIC = "shard.route.total";
    /** Name of the shared breaker settings in application.yml. */
    static final String BREAKER_CONFIG = "shard";

    private final ConsistentHashRing ring;
    private final MeterRegistry meterRegistry;
    private final CircuitBreakerRegistry breakers;
    private final CircuitBreakerConfig breakerConfig;

    @Autowired
    public HashRingShardRouter(ShardProperties properties, MeterRegistry meterRegistry, CircuitBreakerRegistry breakers) {
        this(new ConsistentHashRing(properties.shardNames(), properties.vnodes()), meterRegistry, breakers);
    }

    HashRingShardRouter(ConsistentHashRing ring, MeterRegistry meterRegistry, CircuitBreakerRegistry breakers) {
        this.ring = ring;
        this.meterRegistry = meterRegistry;
        this.breakers = breakers;
        CircuitBreakerConfig base = breakers.getConfiguration(BREAKER_CONFIG).orElseGet(breakers::getDefaultConfig);
        this.breakerConfig = CircuitBreakerConfig.from(base).recordException(HashRingShardRouter::isDatabaseTrouble).build();
    }

    @Override
    public <T> T executeWrite(String key, Supplier<T> operation) {
        return onPrimary(ring.shardFor(key), operation, "primary");
    }

    @Override
    public <T> T executeWriteOnShard(String shard, Supplier<T> operation) {
        return onPrimary(requireKnownShard(shard), operation, "primary");
    }

    @Override
    public <T> T executeRead(String key, Supplier<T> operation) {
        return onReplica(ring.shardFor(key), operation);
    }

    @Override
    public <T> T executeReadOnShard(String shard, Supplier<T> operation) {
        return onReplica(requireKnownShard(shard), operation);
    }

    private <T> T onReplica(String shard, Supplier<T> operation) {
        try {
            return run(shard, ShardContext.Mode.REPLICA, operation, "replica");
        } catch (CallNotPermittedException e) {
            countFallback(shard, ShardContext.Mode.REPLICA);
        } catch (RuntimeException e) {
            if (!isConnectionFailure(e)) {
                throw e; // business exception, or a failed query: running it again elsewhere would not help
            }
        }
        return onPrimary(shard, operation, "replica_fallback");
    }

    private <T> T onPrimary(String shard, Supplier<T> operation, String outcome) {
        try {
            return run(shard, ShardContext.Mode.PRIMARY, operation, outcome);
        } catch (CallNotPermittedException e) {
            countFallback(shard, ShardContext.Mode.PRIMARY);
            throw new ShardUnavailableException(shard, e);
        }
    }

    private <T> T run(String shard, ShardContext.Mode mode, Supplier<T> operation, String outcome) {
        CircuitBreaker breaker = breakers.circuitBreaker(breakerName(shard, mode), breakerConfig);
        ShardContext.set(shard, mode);
        try {
            T result = breaker.executeSupplier(operation);
            meterRegistry.counter(ROUTE_METRIC, "shard", shard, "outcome", outcome).increment();
            return result;
        } finally {
            ShardContext.clear();
        }
    }

    static String breakerName(String shard, ShardContext.Mode mode) {
        return "shard-" + shard + "-" + mode.name().toLowerCase(java.util.Locale.ROOT);
    }

    private String requireKnownShard(String shard) {
        if (!ring.shards().contains(shard)) {
            throw new IllegalArgumentException("unknown shard: " + shard);
        }
        return shard;
    }

    @Override
    public String shardFor(String key) {
        return ring.shardFor(key);
    }

    @Override
    public List<String> shards() {
        return ring.shards();
    }

    /** No connection could be had. */
    private static boolean isConnectionFailure(Throwable e) {
        return e instanceof DataAccessResourceFailureException || e instanceof CannotCreateTransactionException;
    }

    /** What the breaker counts: no connection, or a query that timed out or was cut off. */
    static boolean isDatabaseTrouble(Throwable e) {
        return isConnectionFailure(e) || e instanceof TransientDataAccessException;
    }

    private void countFallback(String shard, ShardContext.Mode mode) {
        meterRegistry.counter("resilience.fallback.total", "breaker", breakerName(shard, mode), "outcome", "fallback").increment();
    }
}
