package io.portfolio.urlshortener.events;

import io.portfolio.urlshortener.analytics.repository.DailyClicksRepository;
import io.portfolio.urlshortener.analytics.repository.LinkStatsRepository;
import io.portfolio.urlshortener.analytics.repository.RawLinkEventRepository;
import io.portfolio.urlshortener.contracts.LinkEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps statistics in step with links: a new link starts at zero even if its alias was used
 * before, and a deleted link's clicks are forgotten. The cache is not touched here; UrlService
 * writes it right after the database.
 */
@Component
public class LinkEventConsumer {

    private final RawLinkEventRepository processed;
    private final LinkStatsRepository stats;
    private final DailyClicksRepository daily;

    public LinkEventConsumer(RawLinkEventRepository processed, LinkStatsRepository stats, DailyClicksRepository daily) {
        this.processed = processed;
        this.stats = stats;
        this.daily = daily;
    }

    @KafkaListener(topics = KafkaConfig.LINKS, groupId = "link-index", autoStartup = "${app.kafka.enabled:false}")
    @Transactional("analyticsTransactionManager")
    public void consume(LinkEvent event) {
        if (processed.insertIgnore(event.eventId(), event.timestamp()) == 0) {
            return; // redelivered
        }
        String code = event.shortCode();
        boolean cleared = switch (event.type()) {
            case CREATED -> {
                stats.insertIfAbsent(code);
                yield stats.startCounting(code, event.timestamp()) == 1;
            }
            case DELETED -> {
                stats.insertIfAbsent(code);
                yield stats.forget(code, event.timestamp()) == 1;
            }
            case UPDATED -> false;
        };
        if (cleared) {
            daily.deleteAllOf(code);
        }
    }
}
