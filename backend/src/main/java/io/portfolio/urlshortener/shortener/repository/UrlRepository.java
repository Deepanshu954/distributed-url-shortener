package io.portfolio.urlshortener.shortener.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import io.portfolio.urlshortener.shortener.entity.Url;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UrlRepository extends JpaRepository<Url, Long> {

    Optional<Url> findByShortCode(String shortCode);

    boolean existsByShortCode(String shortCode);

    @Modifying
    void deleteByShortCode(String shortCode);

    Page<Url> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** Bulk-deletes links that expired before {@code cutoff}; uses {@code ix_links_expires_at}. */
    @Modifying
    @Transactional
    @Query("delete from Url u where u.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
