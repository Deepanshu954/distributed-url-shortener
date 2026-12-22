package io.portfolio.urlshortener.ratelimit;

import io.portfolio.urlshortener.contracts.RateLimiter;
import io.portfolio.urlshortener.contracts.RateLimiter.RateLimitResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;


import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class RateLimitFilterTest {

    private RateLimiter limiter;
    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        limiter = mock(RateLimiter.class);
        filter = new RateLimitFilter(limiter);
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    // --- routing table ------------------------------------------------------

    @Test
    void postApiLinks_usesWriteLimiter_withXffSubject() throws Exception {
        when(limiter.check(anyString(), anyString())).thenReturn(RateLimitResult.allowedResult());

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/links");
        req.addHeader("X-Forwarded-For", "203.0.113.1, 10.0.0.1");
        req.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
        verify(limiter).check(key.capture(), name.capture());
        assertThat(name.getValue()).isEqualTo("write");
        assertThat(key.getValue()).isEqualTo("rl:{ip:203.0.113.1}:write");
        assertThat(chain.getRequest()).isNotNull(); // chain proceeded
        assertThat(res.getStatus()).isEqualTo(200);
    }

    @Test
    void getRedirect_deniedProduces429WithRetryAfter() throws Exception {
        when(limiter.check(anyString(), anyString()))
                .thenReturn(RateLimitResult.denied(1200));

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/abc123");
        req.setRemoteAddr("1.2.3.4");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        verify(limiter).check("rl:{ip:1.2.3.4}:redirect", "redirect");
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("2");
        assertThat(res.getContentAsString()).contains("rate limit exceeded");
        assertThat(res.getContentType()).contains("application/json");
        assertThat(chain.getRequest()).isNull(); // chain did NOT proceed
    }

    /** What the filter decides must match what Spring MVC will run, however the path is written. */
    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {
            "POST,   /api/links,             write",
            "POST,   /api/%6Cinks,           write",     // the controller decodes %6C to 'l'
            "DELETE, /%61pi/links/abc123,    write",
            "PUT,    /api/links/abc123,      write",
            "PATCH,  /api/links/abc123,      write",
            "GET,    /api/links/abc123,      read",
            "GET,    /api/links/abc123/stats,read",
            "GET,    /abc123,                redirect",
            "GET,    /%61bc123,              redirect",
            "HEAD,   /abc123,                redirect",
            "POST,   /abc123,                none",
            "OPTIONS,/api/links,             none",
            "GET,    /abc/deeper,            none",
            "GET,    /actuator/health,       none",
            "GET,    /swagger-ui/index.html, none",
            "GET,    /v3/api-docs,           none",
            "GET,    /favicon.ico,           none"})
    void classifiesTheDecodedPath(String method, String uri, String limiterName) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        assertThat(RateLimitFilter.classify(request)).isEqualTo(limiterName);
    }

    @Test
    void postApiLinks_usesWriteLimiter_and250msRoundsToRetryAfter1() throws Exception {
        when(limiter.check(anyString(), anyString()))
                .thenReturn(RateLimitResult.denied(250));

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/links");
        req.setRemoteAddr("9.9.9.9");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        verify(limiter).check("rl:{ip:9.9.9.9}:write", "write");
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("1");
    }

    // --- degradation --------------------------------------------------------

    @Test
    void failOpen_storeUnavailable_allowsThrough() throws Exception {
        when(limiter.check(anyString(), anyString())).thenReturn(RateLimitResult.failOpen());

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/abc123");
        req.setRemoteAddr("1.2.3.4");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void failClosed_storeUnavailable_returns503() throws Exception {
        when(limiter.check(anyString(), anyString())).thenReturn(RateLimitResult.failClosed());

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/links");
        req.setRemoteAddr("1.2.3.4");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(503);
        assertThat(res.getContentAsString()).contains("rate limiter unavailable");
        assertThat(res.getContentType()).contains("application/json");
        assertThat(res.getHeader("Retry-After")).isNull();
        assertThat(chain.getRequest()).isNull();
    }

    // --- subject extraction -------------------------------------------------

    @Test
    void ipBasedLimiting_usesRemoteIp() throws Exception {
        when(limiter.check(anyString(), anyString())).thenReturn(RateLimitResult.allowedResult());

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/links");
        req.setRemoteAddr("1.2.3.4");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        verify(limiter).check("rl:{ip:1.2.3.4}:write", "write");
    }

    @Test
    void blankXff_fallsBackToRemoteAddr() throws Exception {
        when(limiter.check(anyString(), anyString())).thenReturn(RateLimitResult.allowedResult());

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/abc123");
        req.addHeader("X-Forwarded-For", "");
        req.setRemoteAddr("7.7.7.7");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        verify(limiter).check("rl:{ip:7.7.7.7}:redirect", "redirect");
    }

    @Test
    void allowedFast_chainProceedsAndLimiterCalledOnce() throws Exception {
        when(limiter.check(anyString(), anyString())).thenReturn(RateLimitResult.allowedResult());

        MockHttpServletRequest req = new MockHttpServletRequest("DELETE", "/api/links/abc");
        req.setRemoteAddr("1.2.3.4");
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        verify(limiter, times(1)).check("rl:{ip:1.2.3.4}:write", "write");
        verifyNoMoreInteractions(limiter);
    }
}
