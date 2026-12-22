package io.portfolio.urlshortener.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientIpResolverTest {

    private static MockHttpServletRequest request(String xff, String realIp, String remote) {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/links");
        if (xff != null) req.addHeader("X-Forwarded-For", xff);
        if (realIp != null) req.addHeader("X-Real-IP", realIp);
        req.setRemoteAddr(remote);
        return req;
    }

    @Test
    void ownProxy_prefersRealIpThenFirstForwardedEntry() {
        ClientIpResolver resolver = new ClientIpResolver(0);
        assertThat(resolver.resolve(request("1.1.1.1, 2.2.2.2", "9.9.9.9", "10.0.0.1"))).isEqualTo("9.9.9.9");
        assertThat(resolver.resolve(request("1.1.1.1, 2.2.2.2", null, "10.0.0.1"))).isEqualTo("1.1.1.1");
        assertThat(resolver.resolve(request(null, null, "10.0.0.1"))).isEqualTo("10.0.0.1");
    }

    @Test
    void trustedProxies_takesEntryFromTheRight_soForgedEntriesAreIgnored() {
        MockHttpServletRequest forged = request("6.6.6.6, 203.0.113.5, 10.1.2.3", "10.9.9.9", "10.0.0.1");
        assertThat(new ClientIpResolver(1).resolve(forged)).isEqualTo("10.1.2.3");
        assertThat(new ClientIpResolver(2).resolve(forged)).isEqualTo("203.0.113.5");
    }

    @Test
    void trustedProxies_tooFewEntries_fallsBackToSocketAddress() {
        assertThat(new ClientIpResolver(3).resolve(request("203.0.113.5", "9.9.9.9", "10.0.0.1")))
                .isEqualTo("10.0.0.1");
    }

    @Test
    void malformedValues_areSkipped() {
        ClientIpResolver resolver = new ClientIpResolver(0);
        assertThat(resolver.resolve(request("<script>", "not an ip", "10.0.0.1"))).isEqualTo("10.0.0.1");
        assertThat(resolver.resolve(request("", "", "bad host"))).isEqualTo("unknown");
    }

    @Test
    void negativeTrustedProxies_isRejected() {
        assertThatThrownBy(() -> new ClientIpResolver(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void oneIpv6NetworkIsOneClient() {
        ClientIpResolver resolver = new ClientIpResolver(0);
        MockHttpServletRequest first = new MockHttpServletRequest();
        first.addHeader("X-Real-IP", "2001:db8:1:2::1");
        MockHttpServletRequest second = new MockHttpServletRequest();
        second.addHeader("X-Real-IP", "2001:db8:1:2:ffff:1:2:3");
        assertThat(resolver.resolve(first)).isEqualTo("2001:0db8:0001:0002::/64").isEqualTo(resolver.resolve(second));

        MockHttpServletRequest mapped = new MockHttpServletRequest();
        mapped.addHeader("X-Real-IP", "::ffff:203.0.113.7");
        assertThat(resolver.resolve(mapped)).isEqualTo("203.0.113.7");
    }
}
