package io.portfolio.urlshortener.shortener.controller;

import io.portfolio.urlshortener.common.RequestIdFilter;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.dto.CreateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UpdateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UrlMetadataResponse;
import io.portfolio.urlshortener.shortener.dto.UrlResponse;
import io.portfolio.urlshortener.shortener.service.RedirectService;
import io.portfolio.urlshortener.shortener.service.UrlService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Set;

@RestController
public class UrlController {

    /** This machine, and the container names of Docker Compose. */
    private static final Set<String> INTERNAL_HOSTS = Set.of("localhost", "127.0.0.1", "app1", "app2", "app_backend", "nginx");

    private final UrlService urlService;
    private final RedirectService redirects;
    private final boolean publicListing;
    /** True when {@code app.base-url} is a real address, not the localhost default. */
    private final boolean addressIsKnown;

    public UrlController(UrlService urlService,
                         RedirectService redirects,
                         @Value("${app.public-listing.enabled:false}") boolean publicListing,
                         @Value("${app.base-url:}") String baseUrl) {
        this.urlService = urlService;
        this.redirects = redirects;
        this.publicListing = publicListing;
        this.addressIsKnown = !baseUrl.isBlank() && !isInternal(URI.create(baseUrl).getAuthority());
    }

    /**
     * Creates a short link: 201, or 200 when an Idempotency-Key replays an earlier request.
     * {@code /api/links} is the older name of the same endpoint.
     */
    @PostMapping({"/api/shorten", "/api/links"})
    public ResponseEntity<UrlResponse> create(
            @RequestBody CreateUrlRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId,
            HttpServletRequest httpRequest) {
        UrlService.CreationResult result = urlService.create(request, idempotencyKey, requestId);
        UrlResponse res = result.url();
        String base = publicBaseUrl(httpRequest);
        if (base != null) {
            res = new UrlResponse(res.shortCode(), base + "/" + res.shortCode(), res.longUrl(), res.expiresAt(), res.manageToken());
        }
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(res);
    }

    @GetMapping("/api/links/{shortCode}")
    public UrlMetadataResponse get(@PathVariable String shortCode, HttpServletRequest httpRequest) {
        UrlMetadataResponse meta = urlService.get(shortCode);
        String base = publicBaseUrl(httpRequest);
        return base == null ? meta : new UrlMetadataResponse(meta.shortCode(), base + "/" + meta.shortCode(),
                meta.longUrl(), meta.createdAt(), meta.expiresAt(), meta.customAlias());
    }

    /** Changes destination or expiry. Requires the X-Manage-Token header. */
    @PutMapping("/api/links/{shortCode}")
    public UrlMetadataResponse update(
            @PathVariable String shortCode,
            @RequestBody UpdateUrlRequest request,
            @RequestHeader(value = "X-Manage-Token", required = false) String manageToken,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId) {
        return urlService.update(shortCode, request, manageToken, requestId);
    }

    /** Deletes a link. Requires the X-Manage-Token header. */
    @DeleteMapping("/api/links/{shortCode}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable String shortCode,
            @RequestHeader(value = "X-Manage-Token", required = false) String manageToken,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId) {
        urlService.delete(shortCode, manageToken, requestId);
    }

    /**
     * List recent links of every user (scatter-gather across shards). Off unless
     * {@code app.public-listing.enabled=true}: with no accounts, a public list would
     * expose everyone's destinations and undo unguessable codes. Clients keep their
     * own links (and manage tokens) instead.
     */
    @GetMapping("/api/links")
    public Page<UrlMetadataResponse> listRecent(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (!publicListing) {
            throw new NotFoundException("link listing");
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return urlService.listRecent(PageRequest.of(safePage, safeSize));
    }

    /**
     * The hot path: 302 Found, with the click recorded asynchronously. HEAD answers the same
     * way but is not a visit (link checkers, previews), so it is not counted.
     */
    @RequestMapping(path = "/{shortCode:[0-9a-zA-Z_-]{1,32}}", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<Void> redirect(
            @PathVariable String shortCode,
            @RequestHeader(value = "Referer", required = false) String referrer,
            @RequestHeader(value = "User-Agent", required = false) String userAgent,
            @RequestAttribute(name = RequestIdFilter.ATTRIBUTE, required = false) String requestId,
            HttpServletRequest httpRequest) {
        String longUrl = "HEAD".equals(httpRequest.getMethod())
                ? redirects.resolve(shortCode)
                : redirects.follow(shortCode, referrer, userAgent, requestId);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(longUrl)).build();
    }

    /**
     * The address for short URLs, or null to keep the configured {@code app.base-url}. A configured
     * public address always wins, whatever name the caller used. Without one (a laptop), it is the
     * address the caller used, so links also work from another device on the network.
     */
    private String publicBaseUrl(HttpServletRequest request) {
        if (addressIsKnown) {
            return null;
        }
        String forwardedHost = request.getHeader("X-Forwarded-Host");
        String host = (forwardedHost != null && !forwardedHost.isBlank()) ? forwardedHost : request.getHeader("Host");
        if (host == null || host.isBlank() || isInternal(host)) {
            return null;
        }
        String proto = request.getHeader("X-Forwarded-Proto");
        if (proto == null || proto.isBlank()) {
            proto = request.isSecure() ? "https" : "http";
        }
        return proto + "://" + host;
    }

    private static boolean isInternal(String hostAndPort) {
        return INTERNAL_HOSTS.contains(hostAndPort.replaceFirst(":\\d+$", ""));
    }
}
