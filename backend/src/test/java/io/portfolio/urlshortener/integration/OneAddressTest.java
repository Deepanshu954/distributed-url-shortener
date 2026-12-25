package io.portfolio.urlshortener.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** ADR-013: the pages, the API and the short links on one address, as on the live demo. */
@SpringBootTest(properties = {"ratelimit.enabled=true", "ratelimit.local-fallback=true", "app.base-url=https://sho.rt"})
@AutoConfigureMockMvc
class OneAddressTest {

    /** What browsers send when a person opens an address. */
    private static final String BROWSER = "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8";

    @TempDir
    static Path build;

    @DynamicPropertySource
    static void aBuildOfTheWebApp(DynamicPropertyRegistry registry) throws IOException {
        write("index.html", "<title>the app</title>");
        write("404.html", "<title>no such link</title>");
        write("robots.txt", "Sitemap: https://sho.rt/sitemap.xml");
        write("assets/index-a1b2c3.js", "app()");
        write("guide/index.html", "<title>a section</title>");
        write("guide/assets/index-d4e5f6.css", "a{}");
        Files.writeString(build.resolveSibling(build.getFileName() + "-secret.txt"), "secret");
        registry.add("app.web-dir", build::toString);
    }

    private static void write(String file, String text) throws IOException {
        Files.createDirectories(build.resolve(file).getParent());
        Files.writeString(build.resolve(file), text);
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void theAddressItselfIsTheWebApp() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/index.html")).andExpect(status().isOk()).andExpect(content().string(containsString("the app")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(header().string("Cache-Control", "no-cache")).andExpect(header().exists("Last-Modified"));
    }

    @Test
    void filesWithAHashInTheirNameAreCachedForAYear() throws Exception {
        for (String file : new String[] {"/assets/index-a1b2c3.js", "/guide/assets/index-d4e5f6.css"}) {
            mvc.perform(get(file)).andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"));
        }
        mvc.perform(get("/assets/index-old.js")).andExpect(status().isNotFound());
    }

    @Test
    void theSitesOwnRobotsFileWins() throws Exception {
        mvc.perform(get("/robots.txt")).andExpect(content().string(containsString("https://sho.rt/sitemap.xml")));
    }

    @Test
    void aSectionOpensWithAndWithoutTheSlash() throws Exception {
        mvc.perform(get("/guide")).andExpect(status().isFound()).andExpect(header().string("Location", "/guide/"));
        mvc.perform(get("/guide/")).andExpect(status().isOk()).andExpect(forwardedUrl("/guide/index.html"));
        mvc.perform(get("/guide/index.html")).andExpect(content().string(containsString("a section")));
    }

    @Test
    void shortLinksAndTheApiWorkBesideThePages() throws Exception {
        MvcResult created = mvc.perform(post("/api/shorten").contentType(MediaType.APPLICATION_JSON)
                .content("{\"longUrl\":\"https://example.com/beside\"}")).andExpect(status().isCreated()).andReturn();
        String shortUrl = JsonPath.read(created.getResponse().getContentAsString(), "$.shortUrl");
        assertThat(shortUrl).matches("https://sho\\.rt/[1-9A-HJ-NP-Za-km-z]{7}");
        mvc.perform(get(URI.create(shortUrl).getPath()).header("Accept", BROWSER))
                .andExpect(status().isFound()).andExpect(header().string("Location", "https://example.com/beside"));
    }

    @Test
    void aDeadLinkIsAPageForPeopleAndJsonForPrograms() throws Exception {
        for (String path : new String[] {"/nope1234", "/no/such/page"}) {
            mvc.perform(get(path).header("Accept", BROWSER)).andExpect(status().isNotFound())
                    .andExpect(content().contentType("text/html;charset=UTF-8")).andExpect(content().string(containsString("no such link")));
            mvc.perform(get(path)).andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("not found"));
        }
        mvc.perform(get("/api/links/nope1234").header("Accept", BROWSER))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("not found"));
    }

    @Test
    void nothingOutsideTheFolderIsServed() throws Exception {
        String secret = build.getFileName() + "-secret.txt";
        for (String path : new String[] {"/../" + secret, "/%2e%2e/" + secret, "/assets/..%2f..%2f" + secret, "/guide/%2e%2e/%2e%2e/" + secret}) {
            MvcResult result = mvc.perform(get(URI.create(path))).andReturn();
            assertThat(result.getResponse().getContentAsString()).as(path).doesNotContain("secret\n").isNotEqualTo("secret");
            assertThat(result.getResponse().getStatus()).as(path).isIn(400, 404);
        }
    }
}
