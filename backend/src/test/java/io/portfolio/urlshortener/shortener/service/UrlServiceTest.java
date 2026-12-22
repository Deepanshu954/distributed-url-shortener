package io.portfolio.urlshortener.shortener.service;

import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.LinkEvent;
import io.portfolio.urlshortener.contracts.ShardRouter;
import io.portfolio.urlshortener.contracts.UrlCache;
import io.portfolio.urlshortener.shortener.AliasConflictException;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.ShortCodeCodec;
import io.portfolio.urlshortener.shortener.SnowflakeIdGenerator;
import io.portfolio.urlshortener.shortener.UnauthorizedException;
import io.portfolio.urlshortener.shortener.UrlValidator;
import io.portfolio.urlshortener.shortener.ValidationException;
import io.portfolio.urlshortener.shortener.dto.CreateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UpdateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UrlMetadataResponse;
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
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UrlServiceTest {

    private static final String BASE_URL = "http://localhost:8080";
    private static final String LONG_URL = "https://example.com/some/long/path";
    private static final String REQUEST_ID = "req-123";

    @Mock
    private UrlRepository urlRepository;
    @Mock
    private IdempotencyGuard idempotency;
    @Mock
    private ShardRouter router;
    @Mock
    private EventPublisher publisher;
    @Mock
    private UrlCache urlCache;

    private UrlService service;

    @BeforeEach
    void setUp() {
        lenient().when(router.executeRead(anyString(), any())).thenAnswer(inv ->
                ((Supplier<?>) inv.getArgument(1)).get());
        lenient().when(router.executeWrite(anyString(), any())).thenAnswer(inv ->
                ((Supplier<?>) inv.getArgument(1)).get());
        lenient().when(router.executeReadPrimary(anyString(), any())).thenAnswer(inv ->
                ((Supplier<?>) inv.getArgument(1)).get());
        lenient().when(idempotency.reserve(anyString(), any(), anyString(), anyLong(), any())).thenReturn(Optional.empty());
        lenient().when(urlRepository.save(any(Url.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(urlRepository.findByShortCode(anyString())).thenReturn(Optional.empty());
        lenient().when(urlRepository.existsByShortCode(anyString())).thenReturn(false);

        service = serviceWithCodeLength(UrlService.DEFAULT_CODE_LENGTH);
    }

    private UrlService serviceWithCodeLength(int codeLength) {
        return new UrlService(new SnowflakeIdGenerator(1), new UrlValidator(), urlRepository, idempotency,
                router, publisher, new LinkCache(urlCache), BASE_URL, codeLength);
    }

    private static CreateUrlRequest request(String longUrl) {
        return new CreateUrlRequest(longUrl, null, null, null);
    }

    private static Url urlEntity(String code, Instant expiresAt, String manageToken) {
        return new Url(1L, code, LONG_URL, manageToken, Instant.now().minusSeconds(60), expiresAt, false);
    }

    @Test
    void createsUrlWithBase58CodeAndPublishesCreatedEvent() {
        var result = service.create(request(LONG_URL), null, REQUEST_ID);

        assertThat(result.replayed()).isFalse();
        assertThat(result.url().longUrl()).isEqualTo(LONG_URL);
        assertThat(result.url().shortCode()).hasSize(UrlService.DEFAULT_CODE_LENGTH).matches("[1-9A-HJ-NP-Za-km-z]{" + UrlService.DEFAULT_CODE_LENGTH + "}");
        assertThat(result.url().shortUrl()).isEqualTo(BASE_URL + "/" + result.url().shortCode());
        assertThat(result.url().expiresAt()).isNull();
        assertThat(result.url().manageToken()).isNotBlank();

        ArgumentCaptor<Url> saved = ArgumentCaptor.forClass(Url.class);
        verify(urlRepository).save(saved.capture());
        assertThat(new ShortCodeCodec(UrlService.DEFAULT_CODE_LENGTH).encode(saved.getValue().getId())).isEqualTo(result.url().shortCode());
        // Only the hash is stored; the plain token is returned once.
        assertThat(saved.getValue().getManageToken())
                .isEqualTo(ManageTokens.hash(result.url().manageToken()))
                .hasSize(64)
                .isNotEqualTo(result.url().manageToken());
        assertThat(saved.getValue().isCustomAlias()).isFalse();

        ArgumentCaptor<LinkEvent> event = ArgumentCaptor.forClass(LinkEvent.class);
        verify(publisher).publishLinkEvent(event.capture());
        assertThat(event.getValue().type()).isEqualTo(LinkEvent.Type.CREATED);
        assertThat(event.getValue().shortCode()).isEqualTo(result.url().shortCode());
        assertThat(event.getValue().requestId()).isEqualTo(REQUEST_ID);
    }

    @Test
    void longerConfiguredCodeLengthIsRespected() {
        UrlService serviceWith9 = serviceWithCodeLength(9);
        var result = serviceWith9.create(request(LONG_URL), null, REQUEST_ID);
        assertThat(result.url().shortCode()).hasSize(9).matches("[0-9a-zA-Z]{9}");
    }

    @Test
    void codeLengthTooShortForIdWidthIsRejected() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> serviceWithCodeLength(6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 7");
    }

    @Test
    void routesWriteByShortCode() {
        var result = service.create(request(LONG_URL), null, REQUEST_ID);
        verify(router).executeWrite(eq(result.url().shortCode()), any());
    }

    @Test
    void sameLongUrlTwiceYieldsDistinctCodes_noDedup() {
        var first = service.create(request(LONG_URL), null, REQUEST_ID);
        var second = service.create(request(LONG_URL), null, REQUEST_ID);
        assertThat(first.url().shortCode()).isNotEqualTo(second.url().shortCode());
    }

    @Test
    void invalidUrlRejectedBeforeAnyPersistence() {
        assertThatThrownBy(() -> service.create(request("ftp://example.com"), null, REQUEST_ID))
                .isInstanceOf(ValidationException.class);
        verify(urlRepository, never()).save(any());
        verify(publisher, never()).publishLinkEvent(any());
    }

    @Test
    void ttlSecondsBecomesExpiresAt() {
        var result = service.create(new CreateUrlRequest(LONG_URL, null, null, 3600L), null, REQUEST_ID);
        assertThat(result.url().expiresAt())
                .isCloseTo(Instant.now().plusSeconds(3600), within(5, ChronoUnit.SECONDS));
    }

    @Test
    void explicitExpiresAtWinsOverTtl() {
        Instant explicit = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
        var result = service.create(new CreateUrlRequest(LONG_URL, null, explicit, 60L), null, REQUEST_ID);
        assertThat(result.url().expiresAt()).isEqualTo(explicit);
    }

    @Test
    void pastExpiresAtAndNonPositiveTtlAreRejected() {
        assertThatThrownBy(() -> service.create(
                new CreateUrlRequest(LONG_URL, null, Instant.now().minusSeconds(60), null), null, REQUEST_ID))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.create(
                new CreateUrlRequest(LONG_URL, null, null, 0L), null, REQUEST_ID))
                .isInstanceOf(ValidationException.class);
    }

    // --- custom alias ---

    @Test
    void customAliasIsUsedAsShortCode() {
        var result = service.create(new CreateUrlRequest(LONG_URL, "my-alias", null, null), null, REQUEST_ID);
        assertThat(result.url().shortCode()).isEqualTo("my-alias");
        ArgumentCaptor<Url> saved = ArgumentCaptor.forClass(Url.class);
        verify(urlRepository).save(saved.capture());
        assertThat(saved.getValue().isCustomAlias()).isTrue();
    }

    @Test
    void takenAliasThrowsConflict() {
        when(urlRepository.existsByShortCode("my-alias")).thenReturn(true);
        when(urlRepository.save(any(Url.class))).thenThrow(new DataIntegrityViolationException("duplicate key"));
        assertThatThrownBy(() -> service.create(
                new CreateUrlRequest(LONG_URL, "my-alias", null, null), null, REQUEST_ID))
                .isInstanceOf(AliasConflictException.class);
        verify(publisher, never()).publishLinkEvent(any());
    }

    @Test
    void blocklistedAliasRejected() {
        assertThatThrownBy(() -> service.create(
                new CreateUrlRequest(LONG_URL, "actuator", null, null), null, REQUEST_ID))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("reserved");
        verify(urlRepository, never()).save(any());
    }

    // --- idempotency (see IdempotencyGuardTest and LinkIntegrityTest) ---

    @Test
    void replayReturnsTheEarlierLinkWithoutCreatingOne() {
        when(idempotency.reserve(eq("idem-1"), any(), anyString(), anyLong(), any()))
                .thenReturn(Optional.of(urlEntity("abc1234", null, "hash")));

        var result = service.create(request(LONG_URL), "idem-1", REQUEST_ID);

        assertThat(result.replayed()).isTrue();
        assertThat(result.url().shortCode()).isEqualTo("abc1234");
        assertThat(result.url().manageToken()).isNull(); // only its hash is stored
        verify(urlRepository, never()).save(any());
        verify(publisher, never()).publishLinkEvent(any());
    }

    @Test
    void theKeyIsReservedForExactlyTheLinkThatIsStored() {
        var result = service.create(request(LONG_URL), "idem-new", REQUEST_ID);

        ArgumentCaptor<Url> saved = ArgumentCaptor.forClass(Url.class);
        verify(urlRepository).save(saved.capture());
        verify(idempotency).reserve(eq("idem-new"), any(), eq(result.url().shortCode()), eq(saved.getValue().getId()), any());
    }

    @Test
    void aTakenAliasReleasesTheKey() {
        when(urlRepository.save(any(Url.class))).thenThrow(new DataIntegrityViolationException("duplicate key"));
        when(urlRepository.existsByShortCode("my-alias")).thenReturn(true);
        assertThatThrownBy(() -> service.create(new CreateUrlRequest(LONG_URL, "my-alias", null, null), "idem-2", REQUEST_ID))
                .isInstanceOf(AliasConflictException.class);
        verify(idempotency).release(eq("idem-2"), anyLong());
    }

    @Test
    void anIdThatIsAlreadyUsedIsReplaced() {
        when(urlRepository.save(any(Url.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"))
                .thenAnswer(inv -> inv.getArgument(0));
        var result = service.create(request(LONG_URL), "idem-3", REQUEST_ID);

        ArgumentCaptor<Url> saved = ArgumentCaptor.forClass(Url.class);
        verify(urlRepository, times(2)).save(saved.capture());
        Url first = saved.getAllValues().get(0);
        Url second = saved.getAllValues().get(1);
        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(result.url().shortCode()).isEqualTo(second.getShortCode());
        verify(idempotency).move("idem-3", first.getId(), second.getShortCode(), second.getId());
    }

    // --- metadata read ---

    @Test
    void getUrlReturnsMetadata() {
        Instant created = Instant.now().minusSeconds(5);
        when(urlRepository.findByShortCode("abc123"))
                .thenReturn(Optional.of(new Url(1L, "abc123", LONG_URL, "tok", created, null, true)));

        UrlMetadataResponse meta = service.get("abc123");

        assertThat(meta.shortCode()).isEqualTo("abc123");
        assertThat(meta.shortUrl()).isEqualTo(BASE_URL + "/abc123");
        assertThat(meta.longUrl()).isEqualTo(LONG_URL);
        assertThat(meta.customAlias()).isTrue();
    }

    @Test
    void getUrlUnknownOrExpiredThrowsNotFound() {
        when(urlRepository.findByShortCode("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get("nope")).isInstanceOf(NotFoundException.class);

        when(urlRepository.findByShortCode("gone")).thenReturn(Optional.of(new Url(
                2L, "gone", LONG_URL, "tok", Instant.now().minusSeconds(600),
                Instant.now().minusSeconds(60), false)));
        assertThatThrownBy(() -> service.get("gone")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void createWritesThroughToTheCacheSoTheFirstRedirectSkipsTheReplica() {
        var result = service.create(request(LONG_URL), null, REQUEST_ID);
        verify(urlCache).put(eq(result.url().shortCode()), eq(LONG_URL), any(Duration.class));
    }

    @Test
    void updateUrlEnforcesManageToken() {
        Url existing = new Url(1L, "code1", LONG_URL, "secret-token", Instant.now().minusSeconds(10), null, false);
        when(urlRepository.findByShortCode("code1")).thenReturn(Optional.of(existing));

        // Wrong token -> throws UnauthorizedException
        assertThatThrownBy(() -> service.update("code1", new UpdateUrlRequest("https://newdestination.com", null, null), "wrong-token", REQUEST_ID))
                .isInstanceOf(UnauthorizedException.class);

        // Correct token -> succeeds and caches the new destination
        service.update("code1", new UpdateUrlRequest("https://newdestination.com", null, null), "secret-token", REQUEST_ID);
        verify(urlCache).put(eq("code1"), eq("https://newdestination.com"), any(Duration.class));
    }

    @Test
    void deleteUrlEnforcesManageToken() {
        Url existing = new Url(1L, "code1", LONG_URL, "secret-token", Instant.now().minusSeconds(10), null, false);
        when(urlRepository.findByShortCode("code1")).thenReturn(Optional.of(existing));

        // Wrong token -> throws UnauthorizedException
        assertThatThrownBy(() -> service.delete("code1", "wrong-token", REQUEST_ID))
                .isInstanceOf(UnauthorizedException.class);

        // Correct token -> succeeds and caches "not found" (a lagging replica may still have it)
        service.delete("code1", "secret-token", REQUEST_ID);
        verify(urlCache).putNegative("code1");
    }

    // --- scatter-gather listing ---------------------------------------------

    @Test
    void listRecentMergesShardsIntoExactGlobalPages() {
        java.util.Map<String, List<Url>> rows = java.util.Map.of(
                "shard1", List.of(linkAt("a10", 10), linkAt("a8", 8), linkAt("a6", 6), linkAt("a4", 4)),
                "shard2", List.of(linkAt("b9", 9), linkAt("b7", 7), linkAt("b5", 5), linkAt("b3", 3)));
        String[] current = new String[1];
        when(router.executeReadOnShard(anyString(), any())).thenAnswer(inv -> {
            current[0] = inv.getArgument(0);
            return ((Supplier<?>) inv.getArgument(1)).get();
        });
        when(urlRepository.findAllByOrderByCreatedAtDesc(any())).thenAnswer(inv -> {
            org.springframework.data.domain.Pageable p = inv.getArgument(0);
            List<Url> all = rows.get(current[0]);
            return new org.springframework.data.domain.PageImpl<>(
                    all.subList(0, Math.min(p.getPageSize(), all.size())), p, all.size());
        });
        UrlService sharded = serviceWithShards("shard1", "shard2");

        assertThat(codes(sharded.listRecent(org.springframework.data.domain.PageRequest.of(0, 3)))).containsExactly("a10", "b9", "a8");
        assertThat(codes(sharded.listRecent(org.springframework.data.domain.PageRequest.of(1, 3)))).containsExactly("b7", "a6", "b5");
        var last = sharded.listRecent(org.springframework.data.domain.PageRequest.of(2, 3));
        assertThat(codes(last)).containsExactly("a4", "b3");
        assertThat(last.getTotalElements()).isEqualTo(8);
    }

    @Test
    void listRecentSkipsAnUnreadableShard() {
        when(router.executeReadOnShard(anyString(), any())).thenAnswer(inv -> {
            if ("shard2".equals(inv.getArgument(0))) throw new IllegalStateException("shard2 down");
            return new org.springframework.data.domain.PageImpl<>(List.of(linkAt("a1", 1)));
        });
        assertThat(codes(serviceWithShards("shard1", "shard2").listRecent(org.springframework.data.domain.PageRequest.of(0, 5))))
                .containsExactly("a1");
    }

    @Test
    void listRecentRejectsPagesBeyondTheScatterLimit() {
        assertThatThrownBy(() -> service.listRecent(org.springframework.data.domain.PageRequest.of(200, 100)))
                .isInstanceOf(ValidationException.class);
    }

    private static Url linkAt(String code, long epochSecond) {
        return new Url(epochSecond, code, LONG_URL, "t", Instant.ofEpochSecond(epochSecond), null, false);
    }

    private static List<String> codes(org.springframework.data.domain.Page<io.portfolio.urlshortener.shortener.dto.UrlMetadataResponse> page) {
        return page.getContent().stream().map(io.portfolio.urlshortener.shortener.dto.UrlMetadataResponse::shortCode).toList();
    }

    private UrlService serviceWithShards(String... names) {
        when(router.shards()).thenReturn(List.of(names));
        return service;
    }

}
