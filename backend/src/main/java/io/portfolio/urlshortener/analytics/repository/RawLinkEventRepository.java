package io.portfolio.urlshortener.analytics.repository;

import io.portfolio.urlshortener.analytics.entity.RawLinkEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Which link events were already processed, so a redelivered one is not applied twice. */
@Repository
@Transactional("analyticsTransactionManager")
public interface RawLinkEventRepository extends JpaRepository<RawLinkEvent, UUID> {

    /** @return 1 the first time an event ID is seen, 0 for a duplicate */
    @Modifying
    @Query(value = "INSERT INTO raw_link_events (event_id, created_at) VALUES (:id, :at) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIgnore(@Param("id") UUID eventId, @Param("at") Instant createdAt);

    /** Bulk-deletes dedup records older than {@code cutoff} (beyond any redelivery). */
    @Modifying
    @Query("delete from RawLinkEvent e where e.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);
}
