package io.portfolio.urlshortener.shortener;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.LongSupplier;

/**
 * Compact Snowflake-style ID generator: a 40-bit, time-ordered ID sized for a
 * URL shortener rather than for Twitter-scale throughput.
 *
 * <pre>
 *  39                           12 11      8 7          0
 * ┌────────────────────────────────┬─────────┬────────────┐
 * │ 28-bit seconds since EPOCH     │ 4-bit   │ 8-bit      │
 * │ (~8.5 years: 2026 → mid-2034)  │ node id │ sequence   │
 * └────────────────────────────────┴─────────┴────────────┘
 * </pre>
 *
 * <ul>
 *   <li><b>Capacity:</b> 16 nodes × 256 IDs/second = 4,096 IDs/second cluster-wide.</li>
 *   <li><b>Why 40 bits:</b> 2^40 &lt; 58^7, so every ID maps one-to-one onto a
 *       7-character Base58 short code ({@link ShortCodeCodec}); the classic
 *       64-bit layout would need 11 characters.</li>
 *   <li><b>Unique without a central counter:</b> every node has its own number
 *       ({@link NodeIdProvider}) and the sequence is per node.</li>
 *   <li><b>Sequence exhaustion:</b> the 257th ID in a second waits for the next second.</li>
 *   <li><b>Clock drift:</b> backward drift up to {@link #BACKWARD_TOLERANCE_MS} is
 *       waited out; larger drift throws {@link ClockMovedBackwardsException}
 *       (mapped to 503 — refusing to mint beats risking duplicates).</li>
 * </ul>
 *
 * To scale later, rebalance the three widths below (and the epoch); IDs stay
 * unique as long as {@link #ID_BITS} does not exceed what the code length can hold.
 */
@Component
public class SnowflakeIdGenerator {

    /** 2026-01-01T00:00:00Z. IDs minted under the old 64-bit layout are all ≥ 2^40, so they cannot collide. */
    public static final long EPOCH_MILLIS = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();

    static final int TIMESTAMP_BITS = 28;
    static final int NODE_BITS = 4;
    static final int SEQUENCE_BITS = 8;
    public static final int ID_BITS = TIMESTAMP_BITS + NODE_BITS + SEQUENCE_BITS; // 40

    static final long MAX_TIMESTAMP = (1L << TIMESTAMP_BITS) - 1;
    static final long MAX_NODE_ID = (1L << NODE_BITS) - 1;    // 15
    static final long MAX_SEQUENCE = (1L << SEQUENCE_BITS) - 1; // 255
    static final long BACKWARD_TOLERANCE_MS = 1_000;

    private static final int NODE_SHIFT = SEQUENCE_BITS;
    private static final int TIMESTAMP_SHIFT = NODE_BITS + SEQUENCE_BITS;
    private static final long MILLIS_PER_TICK = 1_000;
    private static final long WAIT_STEP_NANOS = TimeUnit.MILLISECONDS.toNanos(1);

    private final LongSupplier nodeId;
    private final LongSupplier clockMillis;

    private long lastTick = -1L;
    private long sequence = 0L;

    @Autowired
    public SnowflakeIdGenerator(NodeIdProvider node) {
        this(node::nodeId, System::currentTimeMillis);
    }

    /** A fixed node ID (tests, tools). */
    public SnowflakeIdGenerator(long nodeId) {
        this(nodeId, System::currentTimeMillis);
    }

    SnowflakeIdGenerator(long nodeId, LongSupplier clockMillis) {
        this(() -> nodeId, clockMillis);
        requireValidNodeId(nodeId);
    }

    private SnowflakeIdGenerator(LongSupplier nodeId, LongSupplier clockMillis) {
        this.nodeId = nodeId;
        this.clockMillis = clockMillis;
    }

    static long requireValidNodeId(long nodeId) {
        if (nodeId < 0 || nodeId > MAX_NODE_ID) {
            throw new IllegalArgumentException(
                    "app.node-id must be in [0, " + MAX_NODE_ID + "] but was " + nodeId);
        }
        return nodeId;
    }

    /** Mints the next ID. Monotonic per node, unique across threads. */
    public synchronized long nextId() {
        long tick = currentTick();

        if (tick < lastTick) {
            long driftMs = startOfTickMillis(lastTick) - clockMillis.getAsLong();
            if (driftMs > BACKWARD_TOLERANCE_MS) {
                throw new ClockMovedBackwardsException(driftMs);
            }
            tick = waitForTick(lastTick);
        }

        if (tick == lastTick) {
            sequence = (sequence + 1) & MAX_SEQUENCE;
            if (sequence == 0) {
                // All 256 IDs of this second are used — wait for the next second.
                tick = waitForTick(lastTick + 1);
            }
        } else {
            sequence = 0;
        }

        if (tick > MAX_TIMESTAMP) {
            throw new IllegalStateException(
                    "ID timestamp space exhausted: move EPOCH_MILLIS forward or widen TIMESTAMP_BITS");
        }
        lastTick = tick;
        return (tick << TIMESTAMP_SHIFT) | (nodeId.getAsLong() << NODE_SHIFT) | sequence;
    }

    private long currentTick() {
        return Math.floorDiv(clockMillis.getAsLong() - EPOCH_MILLIS, MILLIS_PER_TICK);
    }

    private static long startOfTickMillis(long tick) {
        return EPOCH_MILLIS + tick * MILLIS_PER_TICK;
    }

    /** Parks in 1 ms steps (a tick is a whole second, so spinning would burn a core). */
    private long waitForTick(long targetTick) {
        long tick = currentTick();
        while (tick < targetTick) {
            LockSupport.parkNanos(WAIT_STEP_NANOS);
            tick = currentTick();
        }
        return tick;
    }
}
