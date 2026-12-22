package io.portfolio.urlshortener.shortener.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "links")
public class Url implements Persistable<Long> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "short_code", nullable = false, length = 32, unique = true)
    private String shortCode;

    @Column(name = "long_url", nullable = false, length = 8192)
    private String longUrl;

    @Column(name = "manage_token", length = 64)
    private String manageToken;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "is_custom_alias", nullable = false)
    private boolean isCustomAlias;

    /**
     * True until this object has been stored. IDs are assigned by us, not by the database, so
     * without this Spring Data would treat every new link as an existing one and
     * {@code save()} would UPDATE the row that already has this ID (two nodes sharing a
     * NODE_ID would overwrite each other's links). A true INSERT fails on the primary key instead.
     */
    @Transient
    private boolean isNew;

    protected Url() {
    }

    public Url(Long id, String shortCode, String longUrl, String manageToken,
               Instant createdAt, Instant expiresAt, boolean isCustomAlias) {
        this.id = id;
        this.shortCode = shortCode;
        this.longUrl = longUrl;
        this.manageToken = manageToken;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.isCustomAlias = isCustomAlias;
        this.isNew = true;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.isNew = false;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @Override
    public Long getId() {
        return id;
    }

    public String getShortCode() {
        return shortCode;
    }

    public String getLongUrl() {
        return longUrl;
    }

    public void setLongUrl(String longUrl) {
        this.longUrl = longUrl;
    }

    public String getManageToken() {
        return manageToken;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isCustomAlias() {
        return isCustomAlias;
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && expiresAt.isBefore(now);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Url url)) return false;
        return Objects.equals(id, url.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
