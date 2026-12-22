package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.LinkEvent;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.shortener.AliasConflictException;
import io.portfolio.urlshortener.shortener.InfraUnavailableException;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.ShortCodeCodec;
import io.portfolio.urlshortener.shortener.SnowflakeIdGenerator;
import io.portfolio.urlshortener.shortener.UnauthorizedException;
import io.portfolio.urlshortener.shortener.UrlValidator;
import io.portfolio.urlshortener.shortener.ValidationException;
import io.portfolio.urlshortener.shortener.dto.CreateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UpdateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UrlMetadataResponse;
import io.portfolio.urlshortener.shortener.dto.UrlResponse;
import io.portfolio.urlshortener.shortener.entity.Url;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Creating and managing links. Following them is {@link RedirectService}. */
@Service
public class UrlService {

    private static final Logger log = LoggerFactory.getLogger(UrlService.class);

    public static final int DEFAULT_CODE_LENGTH = 7;
    static final int MAX_ID_ATTEMPTS = 20;
    /** Deepest row a scatter-gather page may reach: every shard reads this many rows. */
    static final int MAX_SCATTER_ROWS = 10_000;
    /** Longest expiry a client may ask for; also keeps date arithmetic within range. */
    static final Duration MAX_LIFETIME = Duration.ofDays(3650);

    private final SnowflakeIdGenerator idGenerator;
    private final UrlValidator validator;
    private final UrlRepository urls;
    private final IdempotencyGuard idempotency;
    private final ShardRouter router;
    private final EventPublisher publisher;
    private final LinkCache cache;
    private final String baseUrl;
    private final ShortCodeCodec shortCodes;

    public UrlService(SnowflakeIdGenerator idGenerator,
                      UrlValidator validator,
                      UrlRepository urls,
                      IdempotencyGuard idempotency,
                      ShardRouter router,
                      EventPublisher publisher,
                      LinkCache cache,
                      @Value("${app.base-url:http://localhost:8080}") String baseUrl,
                      @Value("${app.shortener.code-length:" + DEFAULT_CODE_LENGTH + "}") int codeLength) {
        this.idGenerator = idGenerator;
        this.validator = validator;
        this.urls = urls;
        this.idempotency = idempotency;
        this.router = router;
        this.publisher = publisher;
        this.cache = cache;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.shortCodes = new ShortCodeCodec(codeLength);
    }

    public record CreationResult(UrlResponse url, boolean replayed) {
    }

    /** Creates a link, or returns the one an earlier request with the same key created. */
    public CreationResult create(CreateUrlRequest request, String idempotencyKey, String requestId) {
        Instant now = Instant.now();
        validator.validateUrl(request.longUrl());
        boolean custom = hasText(request.customAlias());
        if (custom) {
            validator.validateAlias(request.customAlias());
        }
        Instant expiresAt = resolveExpiry(request.expiresAt(), request.ttlSeconds(), now);
        String key = hasText(idempotencyKey) ? idempotencyKey : null;

        long id = idGenerator.nextId();
        if (key != null) {
            Optional<Url> earlier = idempotency.reserve(key, request, codeFor(request, id), id, now);
            if (earlier.isPresent()) {
                return new CreationResult(toResponse(earlier.get(), null), true);
            }
        }

        String manageToken = ManageTokens.generate();
        Url url = insert(request, id, key, ManageTokens.hash(manageToken), now, expiresAt);
        cache.write(url);
        publisher.publishLinkEvent(LinkEvent.of(LinkEvent.Type.CREATED, url.getShortCode(), now, requestId));
        log.info("Link created: code={}, id={}, custom={}", url.getShortCode(), url.getId(), custom);
        return new CreationResult(toResponse(url, manageToken), false);
    }

    /**
     * Inserts the link. The primary key and the unique index on short_code reject duplicates;
     * a rejected alias is a conflict, a rejected ID (two nodes sharing a node ID) gets a new one.
     */
    private Url insert(CreateUrlRequest request, long firstId, String key, String tokenHash, Instant now, Instant expiresAt) {
        boolean custom = hasText(request.customAlias());
        long id = firstId;
        for (int attempt = 1; attempt <= MAX_ID_ATTEMPTS; attempt++) {
            String code = codeFor(request, id);
            Url url = new Url(id, code, request.longUrl(), tokenHash, now, expiresAt, custom);
            try {
                return router.executeWrite(code, () -> urls.save(url));
            } catch (DataIntegrityViolationException e) {
                if (custom && router.executeReadPrimary(code, () -> urls.existsByShortCode(code))) {
                    if (key != null) {
                        idempotency.release(key, id);
                    }
                    throw new AliasConflictException(code);
                }
                long nextId = idGenerator.nextId();
                log.warn("ID {} is already used (attempt {}/{}); is another node running with the same NODE_ID?",
                        id, attempt, MAX_ID_ATTEMPTS);
                if (key != null) {
                    idempotency.move(key, id, codeFor(request, nextId), nextId);
                }
                id = nextId;
            }
        }
        throw new InfraUnavailableException("could not find a free ID");
    }

    private String codeFor(CreateUrlRequest request, long id) {
        return hasText(request.customAlias()) ? request.customAlias() : shortCodes.encode(id);
    }

    /** Reads the primary, so the owner sees an edit immediately. */
    public UrlMetadataResponse get(String shortCode) {
        Url url = router.executeReadPrimary(shortCode, () -> urls.findByShortCode(shortCode))
                .filter(u -> !u.isExpired(Instant.now()))
                .orElseThrow(() -> new NotFoundException(shortCode));
        return toMetadataResponse(url);
    }

    /** Changes destination and/or expiry. Needs the link's manage token. */
    public UrlMetadataResponse update(String shortCode, UpdateUrlRequest request, String manageToken, String requestId) {
        if (hasText(request.longUrl())) {
            validator.validateUrl(request.longUrl());
        }
        Instant expiresAt = resolveExpiry(request.expiresAt(), request.ttlSeconds(), Instant.now());

        Url updated = router.executeWrite(shortCode, () -> {
            Url url = findOwned(shortCode, manageToken);
            if (hasText(request.longUrl())) {
                url.setLongUrl(request.longUrl());
            }
            if (expiresAt != null) {
                url.setExpiresAt(expiresAt);
            }
            return urls.save(url);
        });
        cache.write(updated);
        publisher.publishLinkEvent(LinkEvent.of(LinkEvent.Type.UPDATED, shortCode, Instant.now(), requestId));
        return toMetadataResponse(updated);
    }

    /** Deletes a link. Needs its manage token. */
    public void delete(String shortCode, String manageToken, String requestId) {
        router.executeWrite(shortCode, () -> {
            urls.delete(findOwned(shortCode, manageToken));
            return null;
        });
        cache.writeDeleted(shortCode);
        publisher.publishLinkEvent(LinkEvent.of(LinkEvent.Type.DELETED, shortCode, Instant.now(), requestId));
    }

    private Url findOwned(String shortCode, String manageToken) {
        Url url = urls.findByShortCode(shortCode).orElseThrow(() -> new NotFoundException(shortCode));
        if (!ManageTokens.matches(url.getManageToken(), manageToken)) {
            throw new UnauthorizedException("invalid or missing manage token for this link");
        }
        return url;
    }

    /**
     * Newest links across all shards (scatter-gather). Each shard returns its own
     * newest {@code offset + size} rows; merging those and slicing gives the exact
     * global page, because any row on the page is within the first
     * {@code offset + size} of its own shard. A shard that cannot be read is
     * skipped, so the listing degrades instead of failing.
     */
    public Page<UrlMetadataResponse> listRecent(Pageable pageable) {
        long rowsNeeded = pageable.getOffset() + pageable.getPageSize();
        if (rowsNeeded > MAX_SCATTER_ROWS) {
            throw new ValidationException("page is too deep; at most " + MAX_SCATTER_ROWS + " links can be listed");
        }
        Pageable newestRows = PageRequest.of(0, (int) rowsNeeded);

        List<Url> combined = new ArrayList<>();
        long total = 0;
        for (String shard : router.shards()) {
            try {
                Page<Url> shardPage = router.executeReadOnShard(shard,
                        () -> urls.findAllByOrderByCreatedAtDesc(newestRows));
                combined.addAll(shardPage.getContent());
                total += shardPage.getTotalElements();
            } catch (RuntimeException e) {
                log.warn("listRecent: skipping shard {} ({})", shard, e.toString());
            }
        }

        combined.sort(Comparator.comparing(Url::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        int from = (int) Math.min(pageable.getOffset(), combined.size());
        int to = (int) Math.min(rowsNeeded, combined.size());
        List<UrlMetadataResponse> content = combined.subList(from, to).stream().map(this::toMetadataResponse).toList();
        return new PageImpl<>(content, pageable, total);
    }

    /** @return the expiry asked for ({@code expiresAt} wins over {@code ttlSeconds}), or null for none */
    private static Instant resolveExpiry(Instant expiresAt, Long ttlSeconds, Instant now) {
        if (expiresAt == null && ttlSeconds == null) {
            return null;
        }
        if (expiresAt == null) {
            if (ttlSeconds <= 0) {
                throw new ValidationException("ttlSeconds must be positive");
            }
            if (ttlSeconds > MAX_LIFETIME.toSeconds()) {
                throw new ValidationException("ttlSeconds must be at most " + MAX_LIFETIME.toSeconds() + " (10 years)");
            }
            return now.plusSeconds(ttlSeconds);
        }
        if (!expiresAt.isAfter(now)) {
            throw new ValidationException("expiresAt must be in the future");
        }
        if (expiresAt.isAfter(now.plus(MAX_LIFETIME))) {
            throw new ValidationException("expiresAt must be within 10 years");
        }
        return expiresAt;
    }

    /**
     * Only the creating response carries the manage token: the database keeps its
     * hash, so an idempotent replay cannot return it (manageToken is null).
     */
    private UrlResponse toResponse(Url url, String plainManageToken) {
        return new UrlResponse(url.getShortCode(), shortUrlFor(url.getShortCode()),
                url.getLongUrl(), url.getExpiresAt(), plainManageToken);
    }

    private UrlMetadataResponse toMetadataResponse(Url url) {
        return new UrlMetadataResponse(url.getShortCode(), shortUrlFor(url.getShortCode()),
                url.getLongUrl(), url.getCreatedAt(), url.getExpiresAt(), url.isCustomAlias());
    }

    private String shortUrlFor(String shortCode) {
        return baseUrl + "/" + shortCode;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
