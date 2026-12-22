package io.portfolio.urlshortener.ratelimit;

import io.portfolio.urlshortener.contracts.RateLimiter;
import io.portfolio.urlshortener.contracts.RateLimiter.RateLimitResult;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.io.IOException;
import java.util.Set;

/**
 * Applies the token-bucket rate limiter to inbound HTTP requests.
 *
 * <table>
 *   <tr><td>{@code /api/**}, GET or HEAD</td><td>limiter {@code read}</td></tr>
 *   <tr><td>{@code /api/**}, any other method</td><td>limiter {@code write}</td></tr>
 *   <tr><td>{@code /{code}}, GET or HEAD</td><td>limiter {@code redirect}</td></tr>
 *   <tr><td>everything else (actuator, API docs, OPTIONS)</td><td>not limited</td></tr>
 * </table>
 *
 * <p><b>Paths are matched the way Spring MVC matches them</b>, with the same {@link PathPattern}s
 * on the decoded path. Comparing the raw URI instead would let {@code /api/%6Cinks} through:
 * the controller still sees {@code /api/links}, but the filter would not.
 *
 * <p><b>Subject</b>: {@code ip:<addr>} (there are no user accounts), where
 * {@link ClientIpResolver} picks {@code addr} from the proxy headers it is configured to trust.
 *
 * <p><b>Bucket key</b>: {@code rl:{<subject>}:<limiter>} — the hash-tag braces
 * pin every operation on one bucket to a single Redis Cluster slot (ADR-005).
 *
 * <p><b>Outcomes</b>:
 * <ul>
 *   <li>allowed → the request continues</li>
 *   <li>denied ({@code storeUnavailable=false}) → 429 with {@code Retry-After}</li>
 *   <li>denied ({@code storeUnavailable=true}, a fail-closed limiter) → 503</li>
 * </ul>
 *
 * <p>Runs inside the Spring Security chain ({@code SecurityConfig}); {@link FilterRegistrationConfig}
 * keeps the servlet container from running it a second time.
 */
@Component
@ConditionalOnProperty(prefix = "ratelimit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD");
    private static final PathPattern API = PathPatternParser.defaultInstance.parse("/api/**");
    /** The same pattern as {@code UrlController.redirect}. */
    private static final PathPattern SHORT_CODE = PathPatternParser.defaultInstance.parse("/{code:[0-9a-zA-Z_-]{1,32}}");

    private static final String BODY_DENIED = "{\"error\":\"rate limit exceeded\"}";
    private static final String BODY_UNAVAILABLE = "{\"error\":\"rate limiter unavailable\"}";

    private final RateLimiter limiter;
    private final ClientIpResolver clientIps;

    @Autowired
    public RateLimitFilter(RateLimiter limiter, ClientIpResolver clientIps) {
        this.limiter = limiter;
        this.clientIps = clientIps;
    }

    /** For tests: trusts X-Real-IP / X-Forwarded-For as our own nginx sends them. */
    RateLimitFilter(RateLimiter limiter) {
        this(limiter, new ClientIpResolver(0));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String limiterName = classify(request);
        if (limiterName == null) {
            chain.doFilter(request, response);
            return;
        }

        String key = "rl:{ip:" + clientIps.resolve(request) + "}:" + limiterName;
        RateLimitResult decision = limiter.check(key, limiterName);
        if (decision.allowed()) {
            chain.doFilter(request, response);
        } else if (decision.storeUnavailable()) {
            write(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, BODY_UNAVAILABLE);
        } else {
            long seconds = Math.max(1L, (decision.retryAfterMillis() + 999L) / 1000L);
            response.setHeader("Retry-After", Long.toString(seconds));
            write(response, 429, BODY_DENIED);
        }
    }

    /** @return the limiter's name, or {@code null} if the request is not limited */
    static String classify(HttpServletRequest request) {
        String method = request.getMethod();
        if ("OPTIONS".equals(method)) {
            return null;
        }
        PathContainer path = PathContainer.parsePath(request.getRequestURI());
        boolean read = READ_METHODS.contains(method);
        if (API.matches(path)) {
            return read ? "read" : "write";
        }
        return read && SHORT_CODE.matches(path) ? "redirect" : null;
    }

    private static void write(HttpServletResponse response, int status, String body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(body);
    }
}
