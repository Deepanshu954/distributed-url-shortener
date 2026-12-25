package io.portfolio.urlshortener.shortener;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SafeBrowsingClientTest {

    private final RestClient.Builder http = RestClient.builder().baseUrl(SafeBrowsingClient.BASE_URL);
    private final MockRestServiceServer google = MockRestServiceServer.bindTo(http).build();

    private SafeBrowsingClient client(String key) {
        return new SafeBrowsingClient(key, http.build(), CircuitBreakerRegistry.ofDefaults());
    }

    @Test
    void aListedUrlIsRefused() {
        google.expect(requestTo("https://safebrowsing.googleapis.com/v4/threatMatches:find?key=k"))
                .andExpect(jsonPath("$.threatInfo.threatEntries[0].url").value("https://bad.example/"))
                .andRespond(withSuccess("{\"matches\":[{\"threatType\":\"MALWARE\"}]}", MediaType.APPLICATION_JSON));
        UrlValidator validator = new UrlValidator("https://sho.rt", Set.of(), client("k"));
        assertThatThrownBy(() -> validator.validateUrl("https://bad.example/"))
                .isInstanceOf(ValidationException.class).hasMessageContaining("dangerous");
        google.verify();
    }

    @Test
    void anUnlistedUrlIsAllowed() {
        google.expect(requestTo("https://safebrowsing.googleapis.com/v4/threatMatches:find?key=k"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThat(client("k").isDangerous("https://good.example/")).isFalse();
    }

    @Test
    void ifGoogleFailsTheLinkIsAllowed() {
        google.expect(requestTo("https://safebrowsing.googleapis.com/v4/threatMatches:find?key=k")).andRespond(withServerError());
        assertThat(client("k").isDangerous("https://unknown.example/")).isFalse();
    }

    @Test
    void withoutAKeyNothingIsSent() {
        assertThat(client("").isDangerous("https://bad.example/")).isFalse(); // the mock server would fail on any request
    }
}
