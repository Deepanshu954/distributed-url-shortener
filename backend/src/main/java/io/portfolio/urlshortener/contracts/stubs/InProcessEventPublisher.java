package io.portfolio.urlshortener.contracts.stubs;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.LinkEvent;
import io.portfolio.urlshortener.events.ClickConsumer;
import io.portfolio.urlshortener.events.LinkEventConsumer;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The {@link EventPublisher} used when Kafka is off (local runs, the free
 * deployment): events are handled asynchronously inside this process by the
 * same consumers Kafka would feed, so redirects never wait for analytics.
 *
 * <p>Clicks are buffered in a bounded queue and drained in batches of
 * {@value #BATCH_SIZE} every 250 ms (or as soon as a batch is waiting); link
 * events go to a single worker thread. {@code KafkaEventPublisher} replaces this
 * bean when {@code app.kafka.enabled=true}.
 *
 * <p>Unlike Kafka this keeps nothing: an event that fails, or that is still queued when the
 * process is killed, is gone. Every loss the process can see is logged and counted in
 * {@code events.lost{reason=buffer_full|consumer_failed}}.
 */
@Component
public class InProcessEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(InProcessEventPublisher.class);
    static final int BATCH_SIZE = 100;
    /** Backlog cap: beyond this, clicks are dropped (and counted) instead of growing the heap. */
    static final int MAX_BUFFERED_CLICKS = 50_000;

    private final ClickConsumer clickConsumer;
    private final LinkEventConsumer linkEventConsumer;
    private final Counter bufferFull;
    private final Counter consumerFailed;

    // Bounded, with an O(1) size(); ConcurrentLinkedQueue.size() walks the whole queue.
    private final BlockingQueue<ClickEvent> clickBuffer = new LinkedBlockingQueue<>(MAX_BUFFERED_CLICKS);
    /** At most one early flush queued at a time, however fast clicks arrive. */
    private final AtomicBoolean flushQueued = new AtomicBoolean();
    private final ExecutorService linkWorker = Executors.newSingleThreadExecutor(daemon("link-events"));
    private final ScheduledExecutorService clickFlusher = Executors.newSingleThreadScheduledExecutor(daemon("click-events"));

    public InProcessEventPublisher(ClickConsumer clickConsumer, LinkEventConsumer linkEventConsumer, MeterRegistry meters) {
        this.clickConsumer = clickConsumer;
        this.linkEventConsumer = linkEventConsumer;
        this.bufferFull = meters.counter("events.lost", "reason", "buffer_full");
        this.consumerFailed = meters.counter("events.lost", "reason", "consumer_failed");
        clickFlusher.scheduleWithFixedDelay(this::flushBatch, 250, 250, TimeUnit.MILLISECONDS);
    }

    @Override
    public void publishClick(ClickEvent event) {
        if (!clickBuffer.offer(event)) {
            bufferFull.increment();
            if (bufferFull.count() == 1 || bufferFull.count() % 1000 == 0) {
                log.warn("click buffer full ({} events): dropped {} clicks so far", MAX_BUFFERED_CLICKS, (long) bufferFull.count());
            }
            return;
        }
        if (clickBuffer.size() >= BATCH_SIZE && flushQueued.compareAndSet(false, true)) {
            clickFlusher.execute(() -> {
                flushQueued.set(false);
                flushBatch();
            });
        }
    }

    @Override
    public void publishLinkEvent(LinkEvent event) {
        linkWorker.execute(() -> handle(() -> linkEventConsumer.consume(event), "link event"));
    }

    private void flushBatch() {
        ClickEvent event;
        for (int i = 0; i < BATCH_SIZE && (event = clickBuffer.poll()) != null; i++) {
            ClickEvent click = event;
            handle(() -> clickConsumer.consume(click), "click");
        }
    }

    private void handle(Runnable work, String what) {
        try {
            work.run();
        } catch (RuntimeException e) {
            consumerFailed.increment();
            log.warn("{} lost, could not be stored: {}", what, e.toString());
        }
    }

    /** On shutdown: stop the workers, then store what is still queued. */
    @PreDestroy
    public void close() throws InterruptedException {
        clickFlusher.shutdown();
        linkWorker.shutdown();
        linkWorker.awaitTermination(5, TimeUnit.SECONDS);
        clickFlusher.awaitTermination(5, TimeUnit.SECONDS);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!clickBuffer.isEmpty() && System.nanoTime() < deadline) {
            flushBatch();
        }
        if (!clickBuffer.isEmpty()) {
            log.warn("shutting down with {} clicks not stored", clickBuffer.size());
        }
    }

    private static java.util.concurrent.ThreadFactory daemon(String name) {
        return runnable -> {
            Thread thread = new Thread(runnable, name);
            thread.setDaemon(true);
            return thread;
        };
    }
}
