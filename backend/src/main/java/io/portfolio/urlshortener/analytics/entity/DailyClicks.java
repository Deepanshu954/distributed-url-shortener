package io.portfolio.urlshortener.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDate;

/** Clicks of one link on one UTC day. Written with SQL (see the repository), read for the chart. */
@Entity
@Table(name = "link_clicks_daily")
public class DailyClicks {

    @Embeddable
    public record Key(
            @Column(name = "short_code") String shortCode,
            @Column(name = "click_day") LocalDate day) implements Serializable {
    }

    @EmbeddedId
    private Key key;

    @Column(name = "clicks", nullable = false)
    private long clicks;

    protected DailyClicks() {
    }

    public LocalDate getDay() {
        return key.day();
    }

    public long getClicks() {
        return clicks;
    }
}
