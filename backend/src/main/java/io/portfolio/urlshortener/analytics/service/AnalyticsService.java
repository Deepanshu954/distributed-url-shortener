package io.portfolio.urlshortener.analytics.service;

import io.portfolio.urlshortener.analytics.dto.StatsResponse;
import io.portfolio.urlshortener.analytics.entity.LinkStats;
import io.portfolio.urlshortener.analytics.repository.LinkStatsRepository;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {

    private final LinkStatsRepository linkStatsRepository;

    public AnalyticsService(LinkStatsRepository linkStatsRepository) {
        this.linkStatsRepository = linkStatsRepository;
    }

    public StatsResponse getStats(String shortCode) {
        LinkStats stats = linkStatsRepository.findById(shortCode)
                .orElse(new LinkStats(shortCode, 0, null, null));

        return new StatsResponse(
                stats.getShortCode(),
                stats.getClickCount(),
                stats.getLastClickAt(),
                stats.getLastReferrer()
        );
    }
}
