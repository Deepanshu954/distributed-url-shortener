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

/**
 * Reserves a client's Idempotency-Key for one link. Written before the link, so of several
 * parallel requests with the same key exactly one wins the INSERT and creates it.
 */
@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKey implements Persistable<String> {

    @Id
    @Column(name = "\"key\"", length = 128)
    private String key;

    @Column(name = "short_code", nullable = false, length = 32)
    private String shortCode;

    /** ID of the reserved link; tells it apart from a later link that reuses the same alias. */
    @Column(name = "link_id")
    private Long linkId;

    /** SHA-256 of the request, so reusing a key for something else is an error, not a wrong answer. */
    @Column(name = "request_hash", length = 64)
    private String requestHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Transient
    private boolean isNew;

    protected IdempotencyKey() {
    }

    public IdempotencyKey(String key, String shortCode, Long linkId, String requestHash, Instant createdAt) {
        this.key = key;
        this.shortCode = shortCode;
        this.linkId = linkId;
        this.requestHash = requestHash;
        this.createdAt = createdAt;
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
    public String getId() {
        return key;
    }

    public String getShortCode() {
        return shortCode;
    }

    public Long getLinkId() {
        return linkId;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
