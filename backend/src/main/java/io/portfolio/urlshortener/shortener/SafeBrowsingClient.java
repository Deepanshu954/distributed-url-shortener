package io.portfolio.urlshortener.shortener;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Asks Google Safe Browsing whether a destination is known for malware or phishing.
 *
 * <p>Off unless {@code SAFE_BROWSING_API_KEY} is set, because it sends every new destination to
 * Google. If the service is slow or down the link is allowed: a check that blocks all new links
 * whenever a third party has a bad day would do more harm than the links it stops.
 */
@Component
public class SafeBrowsingClient {

    private static final Logger log = LoggerFactory.getLogger(SafeBrowsingClient.class);
    static final String BASE_URL = "https://safebrowsing.googleapis.com";
    private static final Duration TIMEOUT = Duration.ofSeconds(1);

    private final String apiKey;
    private final RestClient http;
    private final CircuitBreaker breaker;

    @Autowired
    public SafeBrowsingClient(@Value("${app.safe-browsing.api-key:}") String apiKey, CircuitBreakerRegistry breakers) {
        this(apiKey, RestClient.builder().requestFactory(withTimeouts()).baseUrl(BASE_URL).build(), breakers);
    }

    SafeBrowsingClient(String apiKey, RestClient http, CircuitBreakerRegistry breakers) {
        this.apiKey = apiKey;
        this.http = http;
        this.breaker = breakers.circuitBreaker("safe-browsing");
    }

    private static SimpleClientHttpRequestFactory withTimeouts() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    /** @return true only if the URL is on a threat list; false if it is not, or if we cannot tell */
    public boolean isDangerous(String url) {
        if (apiKey.isBlank()) {
            return false;
        }
        Map<String, Object> body = Map.of(
                "client", Map.of("clientId", "tinyscale", "clientVersion", "2"),
                "threatInfo", Map.of(
                        "threatTypes", List.of("MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE"),
                        "platformTypes", List.of("ANY_PLATFORM"),
                        "threatEntryTypes", List.of("URL"),
                        "threatEntries", List.of(Map.of("url", url))));
        try {
            JsonNode answer = breaker.executeSupplier(() -> http.post()
                    .uri("/v4/threatMatches:find?key={key}", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class));
            return answer != null && !answer.path("matches").isEmpty();
        } catch (RuntimeException e) {
            // Not e.getMessage(): it can contain the request URL, and with it the API key.
            log.warn("safe browsing check skipped: {}", e.getClass().getSimpleName());
            return false;
        }
    }
}
