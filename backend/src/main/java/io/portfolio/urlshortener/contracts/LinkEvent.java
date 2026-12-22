package io.portfolio.urlshortener.contracts;

import java.time.Instant;
import java.util.UUID;

/**
 * Something happened to a link. Consumers deduplicate on {@code eventId}, like {@link ClickEvent}.
 *
 * @param timestamp when it happened. For CREATED this is the link's creation time, so every
 *                  click on the new link is later and every click on a previous link with the
 *                  same alias is earlier.
 */
public record LinkEvent(
        UUID eventId,
        Type type,
        String shortCode,
        Instant timestamp,
        String requestId) {

    public enum Type { CREATED, UPDATED, DELETED }

    public static LinkEvent of(Type type, String shortCode, Instant timestamp, String requestId) {
        return new LinkEvent(UUID.randomUUID(), type, shortCode, timestamp, requestId);
    }
}
