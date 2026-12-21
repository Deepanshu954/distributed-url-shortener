package io.portfolio.urlshortener.analytics.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.portfolio.urlshortener.analytics.repository.RawClickEventRepository;
import io.portfolio.urlshortener.analytics.repository.RawLinkEventRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LedgerPurgerTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    @Test
    void deletesRecordsOlderThanTheRetention() {
        RawClickEventRepository clicks = mock(RawClickEventRepository.class);
        RawLinkEventRepository links = mock(RawLinkEventRepository.class);
        Instant cutoff = NOW.minus(Duration.ofDays(7));
        when(clicks.deleteCreatedBefore(cutoff)).thenReturn(3);
        when(links.deleteCreatedBefore(cutoff)).thenReturn(1);
        SimpleMeterRegistry meters = new SimpleMeterRegistry();

        new LedgerPurger(clicks, links, Duration.ofDays(7), meters, Clock.fixed(NOW, ZoneOffset.UTC)).purge();

        verify(clicks).deleteCreatedBefore(cutoff);
        verify(links).deleteCreatedBefore(cutoff);
        assertThat(meters.counter("maintenance.purged.total", "table", "raw_click_events").count()).isEqualTo(3);
        assertThat(meters.counter("maintenance.purged.total", "table", "raw_link_events").count()).isEqualTo(1);
    }

    @Test
    void aFailureDoesNotEscapeTheScheduler() {
        RawClickEventRepository clicks = mock(RawClickEventRepository.class);
        RawLinkEventRepository links = mock(RawLinkEventRepository.class);
        when(clicks.deleteCreatedBefore(org.mockito.ArgumentMatchers.any())).thenThrow(new IllegalStateException("db down"));

        new LedgerPurger(clicks, links, Duration.ofDays(7), new SimpleMeterRegistry(), Clock.fixed(NOW, ZoneOffset.UTC)).purge();
    }
}
