package io.portfolio.urlshortener.analytics.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.portfolio.urlshortener.analytics.repository.RawClickEventRepository;
import io.portfolio.urlshortener.analytics.repository.RawLinkEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Deletes old rows from the consumers' dedup ledgers (raw_click_events,
 * raw_link_events). An event ID only has to be remembered while Kafka might
 * still redeliver it, so the retention (default 7 days) is far longer than any
 * redelivery; without this job the ledgers grow by one row per click forever.
 */
@Component
@ConditionalOnProperty(prefix = "app.maintenance", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LedgerPurger {

    static final String METRIC = "maintenance.purged.total";
    private static final Logger log = LoggerFactory.getLogger(LedgerPurger.class);

    private final RawClickEventRepository clicks;
    private final RawLinkEventRepository linkEvents;
    private final Duration retention;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    @Autowired
    public LedgerPurger(RawClickEventRepository clicks,
                        RawLinkEventRepository linkEvents,
                        MeterRegistry meterRegistry,
                        @Value("${app.maintenance.ledger-retention:P7D}") Duration retention) {
        this(clicks, linkEvents, retention, meterRegistry, Clock.systemUTC());
    }

    LedgerPurger(RawClickEventRepository clicks, RawLinkEventRepository linkEvents,
                 Duration retention, MeterRegistry meterRegistry, Clock clock) {
        this.clicks = clicks;
        this.linkEvents = linkEvents;
        this.retention = retention;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @Scheduled(initialDelayString = "${app.maintenance.initial-delay:PT5M}",
               fixedDelayString = "${app.maintenance.interval:PT1H}")
    public void purge() {
        Instant cutoff = clock.instant().minus(retention);
        try {
            int clickRows = clicks.deleteCreatedBefore(cutoff);
            int linkRows = linkEvents.deleteCreatedBefore(cutoff);
            meterRegistry.counter(METRIC, "table", "raw_click_events").increment(clickRows);
            meterRegistry.counter(METRIC, "table", "raw_link_events").increment(linkRows);
            if (clickRows > 0 || linkRows > 0) {
                log.info("purged {} click and {} link dedup records older than {}", clickRows, linkRows, cutoff);
            }
        } catch (RuntimeException e) {
            // The analytics database may be briefly unavailable; the next run retries.
            log.warn("ledger purge skipped: {}", e.toString());
        }
    }
}
