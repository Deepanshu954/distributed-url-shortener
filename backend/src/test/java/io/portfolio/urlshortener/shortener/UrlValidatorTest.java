package io.portfolio.urlshortener.shortener;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlValidatorTest {

    private final UrlValidator validator = new UrlValidator();

    // --- long URL rules ---

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com",
            "http://example.com/path?q=1&r=2#frag",
            "https://sub.domain.example.co.uk:8443/deep/path",
            "https://93.184.216.34/public-ip-is-fine",
            "HTTPS://EXAMPLE.COM/case-insensitive-scheme"
    })
    void acceptsValidHttpUrls(String url) {
        assertThatCode(() -> validator.validateUrl(url)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsMissingUrl(String url) {
        assertThatThrownBy(() -> validator.validateUrl(url)).isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsUrlLongerThan8192() {
        String url = "https://example.com/" + "a".repeat(8200);
        assertThatThrownBy(() -> validator.validateUrl(url)).isInstanceOf(ValidationException.class);
        String maxUrl = "https://example.com/" + "a".repeat(8192 - "https://example.com/".length());
        assertThatCode(() -> validator.validateUrl(maxUrl)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ftp://example.com/file",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "data:text/html,x",
            "//example.com/scheme-relative",
            "example.com/no-scheme"
    })
    void rejectsNonHttpSchemes(String url) {
        assertThatThrownBy(() -> validator.validateUrl(url)).isInstanceOf(ValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com/a b",
            "https://example.com/a\tb",
            "https://example.com/a\nb",
            "https://example.com/a\u0000b",
            "https://example.com/a\u007fb"
    })
    void rejectsWhitespaceAndControlChars(String url) {
        assertThatThrownBy(() -> validator.validateUrl(url)).isInstanceOf(ValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://localhost/x",
            "https://sub.localhost/x",
            "http://127.0.0.1/x",
            "http://127.255.255.254/x",
            "http://0.0.0.0/x",
            "http://10.0.0.5/x",
            "http://172.16.0.1/x",
            "http://172.31.255.255/x",
            "http://192.168.1.1/x",
            "http://169.254.169.254/latest/meta-data",
            "http://[::1]/x",
            "http://[fe80::1]/x",
            "http://[febf::1]/x",               // the whole of fe80::/10
            "http://[fd00::1]/x",
            "http://[::ffff:127.0.0.1]/x",      // IPv4 written as IPv6
            "http://100.64.0.1/x",
            "http://224.0.0.1/x",
            "http://999.1.1.1/x"
    })
    void rejectsLoopbackAndPrivateLiteralHosts(String url) {
        assertThatThrownBy(() -> validator.validateUrl(url)).isInstanceOf(ValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://metadata/latest/meta-data",
            "http://internal-db/login",
            "http://admin/dashboard",
            "http://2130706433/",
            "http://.example.com/",
            "http://example.com./"
    })
    void rejectsSingleWordAndObfuscatedHosts(String url) {
        assertThatThrownBy(() -> validator.validateUrl(url)).isInstanceOf(ValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://172.15.0.1/outside-rfc1918",
            "http://172.32.0.1/outside-rfc1918",
            "http://192.167.1.1/outside-rfc1918",
            "http://11.0.0.1/public",
            "http://[2606:4700:4700::1111]/x"
    })
    void allowsPublicAddresses(String url) {
        assertThatCode(() -> validator.validateUrl(url)).doesNotThrowAnyException();
    }

    @Test
    void rejectsGarbageUrl() {
        assertThatThrownBy(() -> validator.validateUrl("http://exa mple .com"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> validator.validateUrl("https://"))
                .isInstanceOf(ValidationException.class);
    }

    // --- custom alias rules ---

    @ParameterizedTest
    @ValueSource(strings = {"mylink", "my-link_2", "abcd", "A1b2C3",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})  // exactly 30 chars
    void acceptsValidAliases(String alias) {
        assertThatCode(() -> validator.validateAlias(alias)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "abc",                                 // too short (min 4)
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",     // 31 chars — too long (max 30, ADR-011)
            "has space",
            "has.dot",
            "emoji😀code",
            "slash/code"
    })
    void rejectsMalformedAliases(String alias) {
        assertThatThrownBy(() -> validator.validateAlias(alias)).isInstanceOf(ValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"actuator", "swagger-ui", "swagger", "metrics", "health", "admin", "ADMIN", "Health",
            "error", "links", "dashboard", "assets", "learn", "study"})
    void rejectsBlocklistedAliases(String alias) {
        assertThatThrownBy(() -> validator.validateAlias(alias))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("reserved");
    }

    @Test
    void shortBlocklistEntriesAreUnreachableButStillRejected() {
        // "api", "auth", "v3" fail the length/charset gate first — still rejected either way
        assertThatThrownBy(() -> validator.validateAlias("auth")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> validator.validateAlias("api")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> validator.validateAlias("v3")).isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsLinksToThisServiceAndHiddenHosts() {
        UrlValidator validator = new UrlValidator("https://Sho.rt", Set.of("API.host.example"), null);
        for (String own : List.of("http://sho.rt/abc1234", "https://www.sho.rt/", "https://api.host.example/abc1234")) {
            assertThatThrownBy(() -> validator.validateUrl(own)).isInstanceOf(ValidationException.class)
                    .hasMessageContaining("this service");
        }
        assertThatThrownBy(() -> validator.validateUrl("https://google.com@evil.example/")).isInstanceOf(ValidationException.class);
        validator.validateUrl("https://sho.rt.example.com/");
    }
}
