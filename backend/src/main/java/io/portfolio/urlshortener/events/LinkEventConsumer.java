package io.portfolio.urlshortener.events;

import io.portfolio.urlshortener.analytics.entity.LinkStats;
import io.portfolio.urlshortener.analytics.repository.LinkStatsRepository;
import io.portfolio.urlshortener.analytics.repository.RawLinkEventRepository;
import io.portfolio.urlshortener.contracts.LinkEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class LinkEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(LinkEventConsumer.class);

    private final RawLinkEventRepository rawLinkEventRepository;
    private final LinkStatsRepository linkStatsRepository;

    public LinkEventConsumer(RawLinkEventRepository rawLinkEventRepository,
                             LinkStatsRepository linkStatsRepository) {
        this.rawLinkEventRepository = rawLinkEventRepository;
        this.linkStatsRepository = linkStatsRepository;
    }

    @KafkaListener(topics = "link-events", groupId = "link-index", autoStartup = "${app.kafka.enabled:false}")
    @Transactional("analyticsTransactionManager")
    public void consume(LinkEvent event) {
        log.debug("Consumed link event: {}", event.eventId());
        int rows = rawLinkEventRepository.insertIgnore(event.eventId(), event.timestamp());
        if (rows == 0) {
            log.debug("Skipped duplicate link event: {}", event.eventId());
            return;
        }

        switch (event.type()) {
            case CREATED -> {
                log.debug("Link created: {}", event.shortCode());
                if (linkStatsRepository != null && !linkStatsRepository.existsById(event.shortCode())) {
                    try {
                        linkStatsRepository.save(new LinkStats(event.shortCode(), 0, null, null));
                    } catch (Exception ignored) {
                    }
                }
            }
            // The cache is not touched here: UrlService writes it through right after
            // the write. Evicting later (asynchronously) would send the next redirect
            // to a replica that may not have the write yet.
            case UPDATED, DELETED -> log.debug("Link {}: {}", event.type(), event.shortCode());
        }
    }
}
