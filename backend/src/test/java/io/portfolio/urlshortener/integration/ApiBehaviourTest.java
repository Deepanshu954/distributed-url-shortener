package io.portfolio.urlshortener.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The whole application over HTTP, with the production settings and rate limiting on. */
@SpringBootTest(properties = {"ratelimit.enabled=true", "ratelimit.local-fallback=true", "app.base-url=https://sho.rt", "app.other-hosts=api.other-name.example"})
@AutoConfigureMockMvc
class ApiBehaviourTest {

    private static int nextClient = 1;

    @Autowired
    private MockMvc mvc;

    /** Every test uses its own client address, so they do not share rate limits. */
    private final String client = "198.51.100." + nextClient++;

    private MockHttpServletRequestBuilder create(String body) {
        return create("/api/links", body);
    }

    private MockHttpServletRequestBuilder create(String uri, String body) {
        return post(URI.create(uri)).header("X-Real-IP", client).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String linkTo(String url) {
        return "{\"longUrl\":\"" + url + "\"}";
    }

    // --- rate limits ---

    @Test
    void anEncodedPathDoesNotSkipTheWriteLimit() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(create(linkTo("https://example.com/" + i))).andExpect(status().isCreated());
        }
        mvc.perform(create(linkTo("https://example.com/"))).andExpect(status().isTooManyRequests());
        mvc.perform(create("/api/%6Cinks", linkTo("https://example.com/"))).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        mvc.perform(create("/api/shorten", linkTo("https://example.com/"))).andExpect(status().isTooManyRequests());
        mvc.perform(create("/api/s%68orten", linkTo("https://example.com/"))).andExpect(status().isTooManyRequests());
    }

    @Test
    void headAndEncodedCodesShareTheRedirectLimit() throws Exception {
        for (int i = 0; i < 100; i++) {
            mvc.perform((i % 2 == 0 ? head("/nope1234") : get("/nope1234")).header("X-Real-IP", client)).andExpect(status().isNotFound());
        }
        mvc.perform(head("/nope1234").header("X-Real-IP", client)).andExpect(status().isTooManyRequests());
        mvc.perform(get(URI.create("/%6Eope1234")).header("X-Real-IP", client)).andExpect(status().isTooManyRequests());
    }

    @Test
    void readsAreLimitedToo() throws Exception {
        int allowed = 0;
        for (int i = 0; i < 320; i++) {
            allowed += mvc.perform(get("/api/links/nope1234/stats").header("X-Real-IP", client)).andReturn().getResponse().getStatus() == 200 ? 1 : 0;
        }
        assertThat(allowed).isBetween(300, 319); // 300, plus what refills while the loop runs
    }

    // --- bad input is the caller's fault: 4xx, never 500 ---

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"longUrl\":\"https://example.com/\",\"ttlSeconds\":9223372036854775807}",
            "{\"longUrl\":\"https://example.com/\",\"ttlSeconds\":0}",
            "{\"longUrl\":\"https://example.com/\",\"expiresAt\":\"+999999999-01-01T00:00:00Z\"}",
            "{\"longUrl\":\"https://example.com/\",\"customAlias\":\"error\"}",
            "{\"longUrl\":\"https://sho.rt/abc1234\"}",
            "{\"longUrl\":\"https://api.other-name.example/abc1234\"}",
            "{\"longUrl\":\"https://example.com/\",\"customAlias\":\"Resume\"}",
            "{\"longUrl\":\"https://google.com@evil.example/\"}",
            "{\"longUrl\":",
            "null"})
    void invalidBodiesAre400(String body) throws Exception {
        mvc.perform(create(body)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void wrongContentTypeMethodAndParameterHaveTheirOwnStatus() throws Exception {
        mvc.perform(post("/api/links").header("X-Real-IP", client).contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.error").value("unsupported media type"));
        mvc.perform(delete("/api/links").header("X-Real-IP", client)).andExpect(status().isMethodNotAllowed());
        mvc.perform(get("/api/links?page=abc").header("X-Real-IP", client)).andExpect(status().isBadRequest());
        mvc.perform(get("/no/such/page")).andExpect(status().isNotFound());
    }

    @Test
    void reusingAKeyForAnotherUrlIs422() throws Exception {
        mvc.perform(create(linkTo("https://example.com/a")).header("Idempotency-Key", client)).andExpect(status().isCreated());
        mvc.perform(create(linkTo("https://example.com/a")).header("Idempotency-Key", client)).andExpect(status().isOk());
        mvc.perform(create(linkTo("https://example.com/b")).header("Idempotency-Key", client)).andExpect(status().isUnprocessableEntity());
    }

    /** Used to be a 500 for a client that accepts nothing but HTML, because JSON was not acceptable to it. */
    @Test
    void aDeadLinkIs404WhateverTheClientAccepts() throws Exception {
        for (MediaType accepted : List.of(MediaType.TEXT_HTML, MediaType.IMAGE_PNG, MediaType.ALL)) {
            mvc.perform(get("/nope1234").accept(accepted).header("X-Real-IP", client)).andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON)).andExpect(jsonPath("$.error").value("not found"));
        }
    }

    // --- the address of a short link ---

    @Test
    void shortLinksUseTheConfiguredAddressWhateverNameTheCallerUsed() throws Exception {
        MvcResult created = mvc.perform(create("/api/shorten", linkTo("https://example.com/address"))
                        .header("Host", "api.other-name.example").header("X-Forwarded-Host", "evil.example"))
                .andExpect(status().isCreated()).andReturn();
        String code = JsonPath.read(created.getResponse().getContentAsString(), "$.shortCode");
        assertThat((String) JsonPath.read(created.getResponse().getContentAsString(), "$.shortUrl")).isEqualTo("https://sho.rt/" + code);
        mvc.perform(get("/api/links/" + code).header("Host", "api.other-name.example"))
                .andExpect(jsonPath("$.shortUrl").value("https://sho.rt/" + code));
    }

    // --- the life of a link ---

    @Test
    void createFollowEditDelete() throws Exception {
        MvcResult created = mvc.perform(create(linkTo("https://example.com/one"))).andExpect(status().isCreated())
                .andExpect(header().exists("X-Request-Id")).andExpect(header().exists("X-Instance")).andReturn();
        String code = JsonPath.read(created.getResponse().getContentAsString(), "$.shortCode");
        String token = JsonPath.read(created.getResponse().getContentAsString(), "$.manageToken");

        mvc.perform(get("/" + code)).andExpect(status().isFound()).andExpect(header().string("Location", "https://example.com/one"));
        mvc.perform(head("/" + code)).andExpect(status().isFound()); // not a visit
        String stats = "";
        for (int i = 0; i < 50 && !stats.contains("\"clickCount\":1"); i++) {
            Thread.sleep(100); // counted in the background
            stats = mvc.perform(get("/api/links/" + code + "/stats")).andReturn().getResponse().getContentAsString();
        }
        assertThat((Integer) JsonPath.read(stats, "$.clickCount")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(stats, "$.daily[0].clicks")).isEqualTo(1);

        mvc.perform(put("/api/links/" + code).contentType(MediaType.APPLICATION_JSON).content(linkTo("https://example.com/two")))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/links/" + code).header("X-Manage-Token", token).contentType(MediaType.APPLICATION_JSON)
                .content(linkTo("https://example.com/two"))).andExpect(status().isOk());
        mvc.perform(get("/" + code)).andExpect(header().string("Location", "https://example.com/two"));
        mvc.perform(delete("/api/links/" + code).header("X-Manage-Token", token)).andExpect(status().isNoContent());
        mvc.perform(get("/" + code)).andExpect(status().isNotFound());
    }
}
