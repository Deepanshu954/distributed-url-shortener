package io.portfolio.urlshortener.analytics.repository;

import io.portfolio.urlshortener.analytics.entity.DailyClicks;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Repository
@Transactional("analyticsTransactionManager")
public interface DailyClicksRepository extends JpaRepository<DailyClicks, DailyClicks.Key> {

    @Query("select d from DailyClicks d where d.key.shortCode = :code and d.key.day >= :from order by d.key.day")
    List<DailyClicks> findSince(@Param("code") String shortCode, @Param("from") LocalDate from);

    /** Adds one click, creating the day's row if needed. Safe when several consumers do it at once. */
    default void increment(String shortCode, LocalDate day) {
        if (addOne(shortCode, day) == 0) {
            insertIfAbsent(shortCode, day);
            addOne(shortCode, day);
        }
    }

    @Modifying
    @Query(value = "UPDATE link_clicks_daily SET clicks = clicks + 1 WHERE short_code = :code AND click_day = :day", nativeQuery = true)
    int addOne(@Param("code") String shortCode, @Param("day") LocalDate day);

    @Modifying
    @Query(value = "INSERT INTO link_clicks_daily (short_code, click_day, clicks) VALUES (:code, :day, 0) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    int insertIfAbsent(@Param("code") String shortCode, @Param("day") LocalDate day);

    @Modifying
    @Query("delete from DailyClicks d where d.key.shortCode = :code")
    int deleteAllOf(@Param("code") String shortCode);
}
