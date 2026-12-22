package io.portfolio.urlshortener.analytics;

import io.portfolio.urlshortener.analytics.dto.StatsResponse;
import io.portfolio.urlshortener.analytics.repository.DailyClicksRepository;
import io.portfolio.urlshortener.analytics.repository.LinkStatsRepository;
import io.portfolio.urlshortener.analytics.repository.RawClickEventRepository;
import io.portfolio.urlshortener.analytics.service.AnalyticsService;
import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.LinkEvent;
import io.portfolio.urlshortener.events.ClickConsumer;
import io.portfolio.urlshortener.events.LinkEventConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** Every click is counted once, for the right link. Runs against a real database (H2). */
@SpringBootTest
class ClickCountingTest {

    @Autowired
    private ClickConsumer clicks;
    @Autowired
    private LinkEventConsumer links;
    @Autowired
    private AnalyticsService stats;
    @Autowired
    private RawClickEventRepository processed;
    @Autowired
    private LinkStatsRepository rows;
    @Autowired
    private DailyClicksRepository daily;

    private final String code = "c" + UUID.randomUUID().toString().substring(0, 12);
    private final Instant start = Instant.now().minus(Duration.ofHours(1));

    private ClickEvent clickAt(Instant when) {
        return new ClickEvent(UUID.randomUUID(), code, when, "https://ref.example", "UA", "r");
    }

    private void link(LinkEvent.Type type, Instant when) {
        links.consume(LinkEvent.of(type, code, when, "r"));
    }

    @Test
    void aRedeliveredClickCountsOnce() {
        ClickEvent click = clickAt(start);
        clicks.consume(click);
        clicks.consume(click);
        assertThat(stats.getStats(code).clickCount()).isEqualTo(1);
        assertThat(processed.existsById(click.eventId())).isTrue();
    }

    /** Clicks and "created" travel on different topics, so the first click can arrive first. */
    @Test
    void aClickThatOvertakesTheCreatedEventIsKept() {
        clicks.consume(clickAt(start.plusSeconds(1)));
        link(LinkEvent.Type.CREATED, start);
        assertThat(stats.getStats(code).clickCount()).isEqualTo(1);
    }

    @Test
    void aReusedAliasStartsAtZero() {
        link(LinkEvent.Type.CREATED, start);
        clicks.consume(clickAt(start.plusSeconds(1)));
        clicks.consume(clickAt(start.plusSeconds(2)));

        link(LinkEvent.Type.DELETED, start.plusSeconds(10));
        assertThat(stats.getStats(code)).isEqualTo(new StatsResponse(code, 0, null, null, List.of()));

        clicks.consume(clickAt(start.plusSeconds(3))); // late click on the deleted link
        link(LinkEvent.Type.CREATED, start.plusSeconds(20));
        clicks.consume(clickAt(start.plusSeconds(21)));
        assertThat(stats.getStats(code).clickCount()).isEqualTo(1);
    }

    /** Expired links are purged without a "deleted" event. */
    @Test
    void anAliasReusedAfterExpiryStartsAtZeroToo() {
        link(LinkEvent.Type.CREATED, start);
        clicks.consume(clickAt(start.plusSeconds(1)));
        link(LinkEvent.Type.CREATED, start.plusSeconds(100));
        assertThat(stats.getStats(code).clickCount()).isZero();
        assertThat(stats.getStats(code).daily()).isEmpty();
    }

    @Test
    void clicksAreGroupedByUtcDay() {
        Instant today = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        clicks.consume(clickAt(today.minusSeconds(1)));
        clicks.consume(clickAt(today));
        clicks.consume(clickAt(today.plusMillis(1)));
        clicks.consume(clickAt(today.minus(Duration.ofDays(40)))); // counted, but too old for the chart

        LocalDate day = LocalDate.ofInstant(today, ZoneOffset.UTC);
        assertThat(stats.getStats(code).clickCount()).isEqualTo(4);
        assertThat(stats.getStats(code).daily()).containsExactly(
                new StatsResponse.Day(day.minusDays(1), 1), new StatsResponse.Day(day, 2));
    }

    @Test
    void parallelFirstClicksAreAllCounted() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Object>> calls = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                calls.add(Executors.callable(() -> clicks.consume(clickAt(start.plusSeconds(5)))));
            }
            for (var f : pool.invokeAll(calls)) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(rows.findById(code).orElseThrow().getClickCount()).isEqualTo(40);
        assertThat(daily.findSince(code, LocalDate.EPOCH)).singleElement().satisfies(d -> assertThat(d.getClicks()).isEqualTo(40));
    }
}
