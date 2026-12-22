package io.portfolio.urlshortener.shortener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * This node's number in the {@link SnowflakeIdGenerator} ID (0–15).
 *
 * <p>{@code NODE_ID=<number>} fixes it. {@code NODE_ID=auto} leases a free number in Redis
 * ({@code node:<n>} → this instance, for {@link #LEASE}) and renews it, so nodes can be added,
 * and a new version can start next to the old one, without handing out numbers by hand.
 *
 * <p>The lease makes a shared number unlikely, not impossible: Redis may be down (then a random
 * number is used) or lose its data. That is safe, because a duplicate ID fails on the links
 * table's primary key and the link gets another ID; it only costs a retry.
 */
@Component
public class NodeIdProvider implements SmartLifecycle {

    static final Duration LEASE = Duration.ofSeconds(60);
    private static final Logger log = LoggerFactory.getLogger(NodeIdProvider.class);

    /** Extends the lease if it is ours, or takes it again if Redis forgot it. */
    private static final RedisScript<Long> RENEW = new DefaultRedisScript<>("""
            local owner = redis.call('GET', KEYS[1])
            if owner and owner ~= ARGV[1] then return 0 end
            redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
            return 1
            """, Long.class);
    private static final RedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final boolean automatic;
    private final String instance = UUID.randomUUID().toString();
    private volatile long nodeId;
    private volatile boolean leased;
    private volatile boolean running;

    public NodeIdProvider(@Value("${app.node-id}") String configured, StringRedisTemplate redis) {
        this.redis = redis;
        this.automatic = "auto".equalsIgnoreCase(configured.trim());
        if (automatic) {
            this.nodeId = ThreadLocalRandom.current().nextLong(SnowflakeIdGenerator.MAX_NODE_ID + 1);
        } else {
            try {
                this.nodeId = SnowflakeIdGenerator.requireValidNodeId(Long.parseLong(configured.trim()));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("app.node-id must be a number or \"auto\", was: " + configured);
            }
        }
    }

    public long nodeId() {
        return nodeId;
    }

    /** Started after the Redis connection and before the web server; stopped in the reverse order. */
    @Override
    public int getPhase() {
        return 1;
    }

    @Override
    public void start() {
        running = true;
        acquire();
    }

    @Override
    public void stop() {
        release();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    void acquire() {
        if (!automatic) {
            return;
        }
        try {
            for (long i = 0; i <= SnowflakeIdGenerator.MAX_NODE_ID; i++) {
                long candidate = (nodeId + i) % (SnowflakeIdGenerator.MAX_NODE_ID + 1);
                if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(candidate), instance, LEASE))) {
                    nodeId = candidate;
                    leased = true;
                    log.info("leased node ID {}", candidate);
                    return;
                }
            }
            log.warn("all node IDs are leased; sharing {} (duplicate IDs are retried)", nodeId);
        } catch (RuntimeException e) {
            log.warn("cannot lease a node ID, using {} unleased (duplicate IDs are retried): {}", nodeId, e.toString());
        }
    }

    @Scheduled(fixedDelayString = "PT15S", initialDelayString = "PT15S")
    void renew() {
        if (!automatic) {
            return;
        }
        if (!leased) {
            acquire();
            return;
        }
        try {
            Long ours = redis.execute(RENEW, List.of(key(nodeId)), instance, String.valueOf(LEASE.toMillis()));
            if (ours != null && ours == 0L) {
                log.warn("lost node ID {} to another node, leasing a new one", nodeId);
                leased = false;
                acquire();
            }
        } catch (RuntimeException e) {
            log.debug("node ID renewal failed, will retry: {}", e.toString());
        }
    }

    void release() {
        if (!leased) {
            return;
        }
        try {
            redis.execute(RELEASE, List.of(key(nodeId)), instance);
        } catch (RuntimeException e) {
            log.debug("node ID release failed, the lease will expire: {}", e.toString());
        }
    }

    static String key(long nodeId) {
        return "node:" + nodeId;
    }
}
