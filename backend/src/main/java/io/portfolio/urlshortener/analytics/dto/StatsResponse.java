package io.portfolio.urlshortener.analytics.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** @param daily UTC days with clicks in the last 30 days, oldest first; days without clicks are left out */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StatsResponse(
        String shortCode,
        long clickCount,
        Instant lastClickAt,
        String lastReferrer,
        List<Day> daily) {

    public record Day(LocalDate day, long clicks) {
    }
}
