package io.portfolio.urlshortener.integration;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The real stack: two PostgreSQL shards (two schemas of one server), Redis and Kafka, with the
 * production settings. Needs Docker: {@code mvn test -Pdocker-tests}.
 */
@Tag("docker")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.sharding.enabled=true", "ratelimit.enabled=true", "app.kafka.enabled=true", "app.node-id=auto"})
@AutoConfigureTestRestTemplate
class EndToEndIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");
    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.8.0");

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        for (int shard = 0; shard < 2; shard++) {
            String name = "shard" + (shard + 1);
            registry.add("app.sharding.shards[" + shard + "].name", () -> name);
            for (String node : new String[]{"primary", "replica"}) {
                String prefix = "app.sharding.shards[" + shard + "]." + node + ".";
                registry.add(prefix + "jdbc-url", POSTGRES::getJdbcUrl);
                registry.add(prefix + "username", POSTGRES::getUsername);
                registry.add(prefix + "password", POSTGRES::getPassword);
                registry.add(prefix + "pool-size", () -> 4);
            }
        }
        registry.add("app.analytics-db.jdbc-url", POSTGRES::getJdbcUrl);
        registry.add("app.analytics-db.username", POSTGRES::getUsername);
        registry.add("app.analytics-db.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", REDIS::getFirstMappedPort);
    }

    private TestRestTemplate http;

    @Autowired
    void client(TestRestTemplate client) {
        http = client.withRedirects(HttpRedirects.DONT_FOLLOW); // the redirect itself is what we test
    }

    @SuppressWarnings("unchecked")
    private ResponseEntity<Map<String, Object>> call(HttpMethod method, String path, Object body, String... headers) {
        HttpHeaders h = new HttpHeaders();
        for (int i = 0; i < headers.length; i += 2) {
            h.set(headers[i], headers[i + 1]);
        }
        return (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>) http.exchange(path, method, new HttpEntity<>(body, h), Map.class);
    }

    @Test
    void theLifeOfALink() {
        var created = call(HttpMethod.POST, "/api/links", Map.of("longUrl", "https://example.com/one"), "Idempotency-Key", "e2e-1");
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String code = (String) created.getBody().get("shortCode");
        String token = (String) created.getBody().get("manageToken");

        var replay = call(HttpMethod.POST, "/api/links", Map.of("longUrl", "https://example.com/one"), "Idempotency-Key", "e2e-1");
        assertThat(replay.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(replay.getBody()).containsEntry("shortCode", code).doesNotContainKey("manageToken");

        for (int i = 0; i < 3; i++) {
            var redirect = http.getForEntity("/" + code, Void.class);
            assertThat(redirect.getStatusCode()).isEqualTo(HttpStatus.FOUND);
            assertThat(redirect.getHeaders().getLocation()).hasToString("https://example.com/one");
        }
        Awaitility.await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).untilAsserted(() ->
                assertThat(call(HttpMethod.GET, "/api/links/" + code + "/stats", null).getBody()).containsEntry("clickCount", 3));

        assertThat(call(HttpMethod.PUT, "/api/links/" + code, Map.of("longUrl", "https://example.com/two"), "X-Manage-Token", token)
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForEntity("/" + code, Void.class).getHeaders().getLocation()).hasToString("https://example.com/two");

        assertThat(call(HttpMethod.DELETE, "/api/links/" + code, null, "X-Manage-Token", token).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(http.getForEntity("/" + code, Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void linksAreSpreadOverBothShards() throws Exception {
        for (int i = 0; i < 9; i++) { // below the write limit
            call(HttpMethod.POST, "/api/links", Map.of("longUrl", "https://example.com/" + i, "customAlias", "spread-" + i),
                    "X-Real-IP", "198.51.100.7");
        }
        Set<String> used = new HashSet<>();
        try (var db = POSTGRES.createConnection(""); var statement = db.createStatement()) {
            for (String shard : new String[]{"shard1", "shard2"}) {
                try (var rows = statement.executeQuery("SELECT count(*) FROM " + shard + ".links WHERE short_code LIKE 'spread-%'")) {
                    rows.next();
                    if (rows.getInt(1) > 0) {
                        used.add(shard);
                    }
                }
            }
        }
        assertThat(used).containsExactlyInAnyOrder("shard1", "shard2");
    }
}
