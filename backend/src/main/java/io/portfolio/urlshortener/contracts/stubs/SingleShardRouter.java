package io.portfolio.urlshortener.contracts.stubs;

import io.portfolio.urlshortener.contracts.ShardRouter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * Router for a single database: every key lives on "shard1". Used unless
 * {@code app.sharding.enabled=true}, when {@code HashRingShardRouter} takes over.
 */
@Component
public class SingleShardRouter implements ShardRouter {

    @Override
    public <T> T executeWrite(String key, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public <T> T executeRead(String key, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public <T> T executeReadOnShard(String shard, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public <T> T executeWriteOnShard(String shard, Supplier<T> operation) {
        return operation.get();
    }

    @Override
    public List<String> shards() {
        return List.of("shard1");
    }

    @Override
    public String shardFor(String key) {
        return "shard1";
    }
}
