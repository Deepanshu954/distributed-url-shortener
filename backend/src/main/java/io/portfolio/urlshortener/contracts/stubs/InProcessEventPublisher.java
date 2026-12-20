package io.portfolio.urlshortener.contracts.stubs;

import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.LinkEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;

/**
 * The {@link EventPublisher} used when Kafka is off (local runs, the free
 * deployment): events are handled asynchronously inside this process by the
 * same consumers Kafka would feed, so redirects never wait for analytics.
 *
 * <p>Clicks are buffered in a bounded queue and drained in batches of
 * {@value #BATCH_SIZE} every 250 ms (or as soon as a batch is waiting); link
 * events go to a single worker thread. {@code KafkaEventPublisher} replaces this
 * bean when {@code app.kafka.enabled=true}.
 */
@Component
public class InProcessEventPublisher implements EventPublisher {
    private static final Logger log = LoggerFactory.getLogger(InProcessEventPublisher.class);
    static final int BATCH_SIZE = 100;
    /** Backlog cap: beyond this, clicks are dropped (and counted) instead of growing the heap. */
    static final int MAX_BUFFERED_CLICKS = 50_000;

    private final io.portfolio.urlshortener.events.ClickConsumer clickConsumer;
    private final io.portfolio.urlshortener.events.LinkEventConsumer linkEventConsumer;

    // Bounded, with an O(1) size(); ConcurrentLinkedQueue.size() walks the whole queue.
    private final BlockingQueue<ClickEvent> clickBuffer = new LinkedBlockingQueue<>(MAX_BUFFERED_CLICKS);
    private final java.util.concurrent.atomic.AtomicLong droppedClicks = new java.util.concurrent.atomic.AtomicLong();
    /** At most one early flush queued at a time, however fast clicks arrive. */
    private final java.util.concurrent.atomic.AtomicBoolean flushQueued = new java.util.concurrent.atomic.AtomicBoolean();
    private final ExecutorService linkWorker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "async-link-worker");
        t.setDaemon(true);
        return t;
    });

    private final ScheduledExecutorService batchFlusher = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "telemetry-batch-flusher");
        t.setDaemon(true);
        return t;
    });

    public InProcessEventPublisher(
            org.springframework.beans.factory.ObjectProvider<io.portfolio.urlshortener.events.ClickConsumer> clickConsumer,
            org.springframework.beans.factory.ObjectProvider<io.portfolio.urlshortener.events.LinkEventConsumer> linkEventConsumer) {
        this.clickConsumer = clickConsumer.getIfAvailable();
        this.linkEventConsumer = linkEventConsumer.getIfAvailable();

        // Flush buffered click telemetry every 250ms
        this.batchFlusher.scheduleWithFixedDelay(this::flushBatch, 250, 250, TimeUnit.MILLISECONDS);
    }

    @Override
    public void publishClick(ClickEvent event) {
        if (clickConsumer != null && event != null) {
            if (!clickBuffer.offer(event)) {
                long dropped = droppedClicks.incrementAndGet();
                if (dropped == 1 || dropped % 1000 == 0) {
                    log.warn("click buffer full ({} events): dropped {} clicks so far", MAX_BUFFERED_CLICKS, dropped);
                }
                return;
            }
            if (clickBuffer.size() >= BATCH_SIZE && flushQueued.compareAndSet(false, true)) {
                linkWorker.submit(() -> {
                    flushQueued.set(false);
                    flushBatch();
                });
            }
        }
    }

    @Override
    public void publishLinkEvent(LinkEvent event) {
        if (linkEventConsumer != null && event != null) {
            linkWorker.submit(() -> {
                try {
                    linkEventConsumer.consume(event);
                } catch (Exception e) {
                    log.debug("Async link consumer swallow: {}", e.getMessage());
                }
            });
        }
    }

    private void flushBatch() {
        if (clickConsumer == null || clickBuffer.isEmpty()) {
            return;
        }

        int processed = 0;
        ClickEvent event;
        while (processed < BATCH_SIZE && (event = clickBuffer.poll()) != null) {
            try {
                clickConsumer.consume(event);
            } catch (Exception e) {
                log.debug("Batch click consumer swallow: {}", e.getMessage());
            }
            processed++;
        }
    }

    /** Clicks dropped because the buffer was full (for tests and diagnostics). */
    long droppedClicks() {
        return droppedClicks.get();
    }

    @PreDestroy
    public void close() {
        // Drain any remaining events before shutdown
        while (!clickBuffer.isEmpty()) {
            flushBatch();
        }
        batchFlusher.shutdown();
        linkWorker.shutdown();
    }
}
