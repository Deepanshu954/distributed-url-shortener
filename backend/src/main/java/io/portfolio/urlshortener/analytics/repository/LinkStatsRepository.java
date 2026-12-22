package io.portfolio.urlshortener.analytics.repository;

import io.portfolio.urlshortener.analytics.entity.LinkStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * One row per short code. Rows are created with {@code ON CONFLICT DO NOTHING} and changed with
 * single UPDATE statements, so consumers of different topics can touch the same row at the same
 * time without losing clicks. (Reading an entity, changing it and saving it would.)
 */
@Repository
@Transactional("analyticsTransactionManager")
public interface LinkStatsRepository extends JpaRepository<LinkStats, String> {

    /** Makes sure the row exists; never touches an existing one. */
    @Modifying
    @Query(value = "INSERT INTO link_stats (short_code, click_count) VALUES (:code, 0) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("code") String shortCode);

    /** @return false if the click is older than this link, i.e. it was made on an earlier link with the same alias */
    default boolean countClick(String shortCode, Instant clickedAt, String referrer) {
        if (addOne(shortCode, clickedAt, referrer) == 1) {
            return true;
        }
        insertIfAbsent(shortCode); // 0 if another click created the row a moment ago: count on that one
        return addOne(shortCode, clickedAt, referrer) == 1;
    }

    @Modifying
    @Query("""
            update LinkStats s set s.clickCount = s.clickCount + 1, s.lastClickAt = :clickedAt,
                   s.lastReferrer = coalesce(:referrer, s.lastReferrer)
            where s.shortCode = :code and (s.countedSince is null or s.countedSince <= :clickedAt)""")
    int addOne(@Param("code") String shortCode, @Param("clickedAt") Instant clickedAt, @Param("referrer") String referrer);

    /**
     * A link was created: clears what an earlier link with the same alias left behind. Does
     * nothing if the new link already has clicks (they can arrive before the "created" event).
     *
     * @return 1 if the row was cleared
     */
    @Modifying
    @Query("""
            update LinkStats s set s.clickCount = 0, s.lastClickAt = null, s.lastReferrer = null, s.countedSince = :createdAt
            where s.shortCode = :code and (s.lastClickAt is null or s.lastClickAt < :createdAt)""")
    int startCounting(@Param("code") String shortCode, @Param("createdAt") Instant createdAt);

    /** A link was deleted: forget its clicks and ignore late ones. */
    @Modifying
    @Query("""
            update LinkStats s set s.clickCount = 0, s.lastClickAt = null, s.lastReferrer = null, s.countedSince = :deletedAt
            where s.shortCode = :code and (s.countedSince is null or s.countedSince < :deletedAt)""")
    int forget(@Param("code") String shortCode, @Param("deletedAt") Instant deletedAt);
}
