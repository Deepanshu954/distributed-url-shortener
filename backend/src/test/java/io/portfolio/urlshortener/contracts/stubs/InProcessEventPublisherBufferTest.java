package io.portfolio.urlshortener.contracts.stubs;

import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.events.ClickConsumer;
import io.portfolio.urlshortener.events.LinkEventConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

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
    @SuppressWarnings("unchecked")
    void dropsClicksBeyondTheBufferCapInsteadOfGrowingWithoutLimit() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger consumed = new AtomicInteger();
        ClickConsumer consumer = mock(ClickConsumer.class);
        doAnswer(inv -> {
            release.await(10, TimeUnit.SECONDS); // a stalled analytics DB
            consumed.incrementAndGet();
            return null;
        }).when(consumer).consume(any());
        ObjectProvider<ClickConsumer> clicks = mock(ObjectProvider.class);
        when(clicks.getIfAvailable()).thenReturn(consumer);
        ObjectProvider<LinkEventConsumer> links = mock(ObjectProvider.class);

        InProcessEventPublisher publisher = new InProcessEventPublisher(clicks, links);
        int extra = 500;
        for (int i = 0; i < InProcessEventPublisher.MAX_BUFFERED_CLICKS + extra; i++) {
            publisher.publishClick(ClickEvent.of("abc1234", null, null, "r"));
        }
        // At most the two drain threads can each hold one event outside the buffer.
        assertThat(publisher.droppedClicks()).isBetween((long) extra - 2, (long) extra);

        release.countDown();
        publisher.close();
        assertThat(consumed.get() + publisher.droppedClicks()).isEqualTo(InProcessEventPublisher.MAX_BUFFERED_CLICKS + extra);
    }
}
