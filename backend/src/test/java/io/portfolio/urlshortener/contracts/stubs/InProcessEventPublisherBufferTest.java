package io.portfolio.urlshortener.contracts.stubs;

import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.events.ClickConsumer;
import io.portfolio.urlshortener.events.LinkEventConsumer;
import org.junit.jupiter.api.Test;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InProcessEventPublisherBufferTest {

    @Test
    void dropsClicksBeyondTheBufferCapInsteadOfGrowingWithoutLimit() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger consumed = new AtomicInteger();
        ClickConsumer consumer = mock(ClickConsumer.class);
        doAnswer(inv -> {
            release.await(10, TimeUnit.SECONDS); // a stalled analytics DB
            consumed.incrementAndGet();
            return null;
        }).when(consumer).consume(any());
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        InProcessEventPublisher publisher = new InProcessEventPublisher(consumer, mock(LinkEventConsumer.class), meters);
        int extra = 500;
        for (int i = 0; i < InProcessEventPublisher.MAX_BUFFERED_CLICKS + extra; i++) {
            publisher.publishClick(ClickEvent.of("abc1234", null, null, "r"));
        }
        // At most the two drain threads can each hold one event outside the buffer.
        assertThat(dropped(meters)).isBetween((long) extra - 2, (long) extra);

        release.countDown();
        publisher.close();
        assertThat(consumed.get() + dropped(meters)).isEqualTo(InProcessEventPublisher.MAX_BUFFERED_CLICKS + extra);
    }

    @Test
    void aClickThatCannotBeStoredIsCounted() throws Exception {
        ClickConsumer consumer = mock(ClickConsumer.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("db down")).when(consumer).consume(any());
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        InProcessEventPublisher publisher = new InProcessEventPublisher(consumer, mock(LinkEventConsumer.class), meters);
        publisher.publishClick(ClickEvent.of("abc1234", null, null, "r"));
        publisher.close();
        assertThat(meters.counter("events.lost", "reason", "consumer_failed").count()).isEqualTo(1);
    }

    private static long dropped(SimpleMeterRegistry meters) {
        return (long) meters.counter("events.lost", "reason", "buffer_full").count();
    }
}
