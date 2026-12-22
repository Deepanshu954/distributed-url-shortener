package io.portfolio.urlshortener.analytics.service;

import io.portfolio.urlshortener.analytics.dto.StatsResponse;
import io.portfolio.urlshortener.analytics.repository.DailyClicksRepository;
import io.portfolio.urlshortener.analytics.repository.LinkStatsRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class AnalyticsService {

    static final int CHART_DAYS = 30;

    private final LinkStatsRepository stats;
    private final DailyClicksRepository daily;

    public AnalyticsService(LinkStatsRepository stats, DailyClicksRepository daily) {
        this.stats = stats;
        this.daily = daily;
    }

    /** Zeros for a code without clicks: statistics do not reveal whether a code exists. */
    public StatsResponse getStats(String shortCode) {
        return stats.findById(shortCode)
                .map(s -> new StatsResponse(shortCode, s.getClickCount(), s.getLastClickAt(), s.getLastReferrer(), lastDays(shortCode)))
                .orElseGet(() -> new StatsResponse(shortCode, 0, null, null, List.of()));
    }

    private List<StatsResponse.Day> lastDays(String shortCode) {
        LocalDate from = LocalDate.now(ZoneOffset.UTC).minusDays(CHART_DAYS - 1);
        return daily.findSince(shortCode, from).stream()
                .map(d -> new StatsResponse.Day(d.getDay(), d.getClicks()))
                .toList();
    }
}
