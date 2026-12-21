package io.portfolio.urlshortener.analytics.controller;

import io.portfolio.urlshortener.analytics.dto.StatsResponse;
import io.portfolio.urlshortener.analytics.service.AnalyticsService;
import org.springframework.web.bind.annotation.*;

@RestController
public class StatsController {

    private final AnalyticsService analyticsService;

    public StatsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    /**
     * Query click analytics for a specific short code.
     */
    @GetMapping("/api/links/{code}/stats")
    public StatsResponse getStats(@PathVariable String code) {
        return analyticsService.getStats(code);
    }
}
