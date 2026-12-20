package io.portfolio.urlshortener.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** robots.txt must be served as a static file, not swallowed by the /{shortCode} redirect route. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.node-id=1",
        "app.kafka.enabled=false",
        "ratelimit.enabled=false",
        "app.analytics-db.jdbc-url=jdbc:h2:mem:analytics_robots;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "app.analytics-db.username=sa",
        "app.analytics-db.password=",
        "app.analytics-db.pool-size=2"
})
class RobotsTxtTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesRobotsTxtThatKeepsTheApiOutOfSearchIndexes() throws Exception {
        mvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Disallow: /api/")))
                .andExpect(content().string(containsString("Disallow: /actuator/")));
    }
}
