package io.portfolio.urlshortener.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Written with SQL updates only (see the repository), read as an entity. */
@Entity
@Table(name = "link_stats")
public class LinkStats {

    @Id
    @Column(name = "short_code")
    private String shortCode;

    @Column(name = "click_count", nullable = false)
    private long clickCount;

    @Column(name = "last_click_at")
    private Instant lastClickAt;

    @Column(name = "last_referrer", length = 1024)
    private String lastReferrer;

    /** Earlier clicks belong to a previous link with this alias; null = count everything. */
    @Column(name = "counted_since")
    private Instant countedSince;

    protected LinkStats() {
    }

    public String getShortCode() {
        return shortCode;
    }

    public long getClickCount() {
        return clickCount;
    }

    public Instant getLastClickAt() {
        return lastClickAt;
    }

    public String getLastReferrer() {
        return lastReferrer;
    }
}
