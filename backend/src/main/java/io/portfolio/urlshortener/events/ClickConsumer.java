package io.portfolio.urlshortener.events;

import io.portfolio.urlshortener.analytics.repository.DailyClicksRepository;
import io.portfolio.urlshortener.analytics.repository.LinkStatsRepository;
import io.portfolio.urlshortener.analytics.repository.RawClickEventRepository;
import io.portfolio.urlshortener.contracts.ClickEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;

/** Counts clicks. One transaction per event: remembering the event ID and counting it succeed or fail together. */
@Component
public class ClickConsumer {

    private final RawClickEventRepository processed;
    private final LinkStatsRepository stats;
    private final DailyClicksRepository daily;

    public ClickConsumer(RawClickEventRepository processed, LinkStatsRepository stats, DailyClicksRepository daily) {
        this.processed = processed;
        this.stats = stats;
        this.daily = daily;
    }

    @KafkaListener(topics = KafkaConfig.CLICKS, groupId = "analytics", autoStartup = "${app.kafka.enabled:false}")
    @Transactional("analyticsTransactionManager")
    public void consume(ClickEvent event) {
        if (processed.insertIgnore(event.eventId(), event.timestamp()) == 0) {
            return; // redelivered
        }
        if (stats.countClick(event.shortCode(), event.timestamp(), event.referrer())) {
            daily.increment(event.shortCode(), event.timestamp().atZone(ZoneOffset.UTC).toLocalDate());
        }
    }
}
