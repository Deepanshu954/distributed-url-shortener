package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.contracts.UrlCache;
import io.portfolio.urlshortener.contracts.UrlCache.Hit;
import io.portfolio.urlshortener.contracts.UrlCache.Miss;
import io.portfolio.urlshortener.contracts.UrlCache.NegativeHit;
import io.portfolio.urlshortener.shortener.InfraUnavailableException;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.entity.Url;
import io.portfolio.urlshortener.shortener.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.QueryTimeoutException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RedirectServiceTest {

    private static final String LONG_URL = "https://example.com/some/long/path";

    @Mock
    private UrlRepository urls;
    @Mock
    private ShardRouter router;
    @Mock
    private EventPublisher publisher;
    @Mock
    private UrlCache cache;

    private RedirectService redirects;

    @BeforeEach
    void setUp() {
        when(router.executeRead(anyString(), any())).thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        redirects = new RedirectService(new LinkCache(cache), router, urls, publisher);
    }

    private static Url link(Instant expiresAt) {
        return new Url(1L, "abc123", LONG_URL, null, Instant.now().minusSeconds(60), expiresAt, false);
    }

    @Test
    void cacheHitRedirectsWithoutTouchingTheDatabaseAndPublishesAClick() {
        when(cache.get("abc123")).thenReturn(new Hit(LONG_URL));

        assertThat(redirects.follow("abc123", "https://ref.example", "TestUA/1.0", "req-9")).isEqualTo(LONG_URL);
        verifyNoInteractions(router, urls);

        ArgumentCaptor<ClickEvent> click = ArgumentCaptor.forClass(ClickEvent.class);
        verify(publisher).publishClick(click.capture());
        assertThat(click.getValue().shortCode()).isEqualTo("abc123");
        assertThat(click.getValue().referrer()).isEqualTo("https://ref.example");
        assertThat(click.getValue().userAgent()).isEqualTo("TestUA/1.0");
        assertThat(click.getValue().requestId()).isEqualTo("req-9");
    }

    @Test
    void resolvingWithoutFollowingIsNotAClick() {
        when(cache.get("abc123")).thenReturn(new Hit(LONG_URL));
        assertThat(redirects.resolve("abc123")).isEqualTo(LONG_URL);
        verifyNoInteractions(publisher);
    }

    @Test
    void negativeHitIs404WithoutDatabaseAndWithoutClick() {
        when(cache.get("abc123")).thenReturn(new NegativeHit());
        assertThatThrownBy(() -> redirects.follow("abc123", null, null, "req")).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(router, urls, publisher);
    }

    @Test
    void theLockHolderLoadsAndFillsOnlyTheGap() {
        when(cache.get("abc123")).thenReturn(new Miss());
        when(cache.tryLock("abc123")).thenReturn(true);
        when(urls.findByShortCode("abc123")).thenReturn(Optional.of(link(null)));

        assertThat(redirects.follow("abc123", null, null, "req")).isEqualTo(LONG_URL);
        verify(cache).putIfAbsent(eq("abc123"), eq(LONG_URL), any(Duration.class));
        verify(cache, never()).put(anyString(), anyString(), any()); // would overwrite a newer value
        verify(cache).unlock("abc123");
        verify(publisher).publishClick(any());
    }

    @Test
    void whoeverDoesNotHoldTheLockWaitsForTheCache() {
        when(cache.get("abc123")).thenReturn(new Miss(), new Miss(), new Hit(LONG_URL));
        when(cache.tryLock("abc123")).thenReturn(false);
        assertThat(redirects.resolve("abc123")).isEqualTo(LONG_URL);
        verifyNoInteractions(urls);
    }

    @Test
    void ifTheHolderNeverDeliversTheOthersReadTheDatabase() {
        when(cache.get("abc123")).thenReturn(new Miss());
        when(cache.tryLock("abc123")).thenReturn(false);
        when(urls.findByShortCode("abc123")).thenReturn(Optional.of(link(null)));
        assertThat(redirects.resolve("abc123")).isEqualTo(LONG_URL);
        verify(cache, times(1 + RedirectService.NON_HOLDER_RETRIES)).get("abc123");
    }

    @Test
    void unknownAndExpiredCodesAreCachedAsMissing() {
        when(cache.get("abc123")).thenReturn(new Miss());
        when(cache.tryLock("abc123")).thenReturn(true);
        when(urls.findByShortCode("abc123")).thenReturn(Optional.empty(), Optional.of(link(Instant.now().minusSeconds(1))));

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> redirects.follow("abc123", null, null, "req")).isInstanceOf(NotFoundException.class);
        }
        verify(cache, times(2)).putNegativeIfAbsent("abc123");
        verify(cache, times(2)).unlock("abc123");
        verify(publisher, never()).publishClick(any());
    }

    @Test
    void databaseFailureIs503Never404() {
        when(cache.get("abc123")).thenReturn(new Miss());
        when(cache.tryLock("abc123")).thenReturn(true);
        when(urls.findByShortCode("abc123")).thenThrow(new QueryTimeoutException("db down"));

        assertThatThrownBy(() -> redirects.follow("abc123", null, null, "req")).isInstanceOf(InfraUnavailableException.class);
        verify(cache).unlock("abc123");
        verify(cache, never()).putNegativeIfAbsent(anyString());
        verify(publisher, never()).publishClick(any());
    }
}
