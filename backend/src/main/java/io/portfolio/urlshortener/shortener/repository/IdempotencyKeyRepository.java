package io.portfolio.urlshortener.shortener.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import io.portfolio.urlshortener.shortener.entity.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, String> {

    /** Bulk-deletes keys older than {@code cutoff} (only the last 24 h can be replayed). */
    @Modifying
    @Transactional
    @Query("delete from IdempotencyKey k where k.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);

    /**
     * Compare-and-set: points the key at another link, only if nobody changed it since it was
     * read ({@code seenAt} is its created_at then). Returns 1 for the winner, 0 for everyone else.
     */
    @Modifying
    @Transactional
    @Query("update IdempotencyKey k set k.shortCode = :code, k.linkId = :linkId, k.requestHash = :hash, k.createdAt = :now "
            + "where k.key = :key and k.createdAt = :seenAt")
    int takeOver(@Param("key") String key, @Param("seenAt") Instant seenAt, @Param("code") String code,
                 @Param("linkId") Long linkId, @Param("hash") String hash, @Param("now") Instant now);

    /** Follows a link that had to be given another ID (ID collision). */
    @Modifying
    @Transactional
    @Query("update IdempotencyKey k set k.shortCode = :code, k.linkId = :newId where k.key = :key and k.linkId = :oldId")
    int move(@Param("key") String key, @Param("oldId") Long oldId, @Param("code") String code, @Param("newId") Long newId);

    /** Frees a key whose link was definitely not created. */
    @Modifying
    @Transactional
    @Query("delete from IdempotencyKey k where k.key = :key and k.linkId = :linkId")
    int release(@Param("key") String key, @Param("linkId") Long linkId);
}
