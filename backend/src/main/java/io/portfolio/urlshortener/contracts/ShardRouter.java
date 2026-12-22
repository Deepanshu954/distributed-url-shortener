package io.portfolio.urlshortener.contracts;

import java.util.List;
import java.util.function.Supplier;

/**
 * Routes an operation to the shard owning {@code key}.
 *
 * <p>The routing key is always the short code (never user id): the redirect hot
 * path must resolve its shard with zero lookups (ADR-002).
 *
 * <p>Implementations MUST guarantee:
 * <ul>
 *   <li>Same key → same shard, always (stable hashing).</li>
 *   <li>{@code executeWrite} runs against the shard primary.</li>
 *   <li>{@code executeRead} prefers the shard replica and falls back to the
 *       primary exactly once on replica failure.</li>
 *   <li>Routing context is cleared after the supplier returns (finally).</li>
 *   <li>No operation ever spans two shards in one transaction.</li>
 * </ul>
 */
public interface ShardRouter {

    <T> T executeWrite(String key, Supplier<T> operation);

    <T> T executeRead(String key, Supplier<T> operation);

    /**
     * Reads the shard primary, for reads that must see the latest write (a replica lags behind):
     * idempotency checks, and an owner looking at a link they just changed.
     */
    default <T> T executeReadPrimary(String key, Supplier<T> operation) {
        return executeWrite(key, operation);
    }

    /** Name of the shard that owns {@code key} (for metrics/tests). */
    String shardFor(String key);

    /**
     * Names of the shards this router actually routes to: the targets for
     * scatter-gather reads and maintenance. Use this rather than configuration,
     * which may list shards while sharding is switched off.
     */
    List<String> shards();

    /**
     * Runs a read on the shard with this name (replica first, same fallback as
     * {@link #executeRead}), for scatter-gather queries that must visit every
     * shard. Unlike {@code executeRead}, the argument is a shard name, not a
     * routing key: it is not hashed onto the ring.
     *
     * @throws IllegalArgumentException if no shard has this name
     */
    <T> T executeReadOnShard(String shard, Supplier<T> operation);

    /**
     * Runs a write on the primary of the shard with this name, for maintenance
     * work that must touch every shard (e.g. purging expired rows). The argument
     * is a shard name, not a routing key.
     *
     * @throws IllegalArgumentException if no shard has this name
     */
    <T> T executeWriteOnShard(String shard, Supplier<T> operation);
}
