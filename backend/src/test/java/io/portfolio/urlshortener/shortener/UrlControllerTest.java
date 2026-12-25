package io.portfolio.urlshortener.shortener;

import io.portfolio.urlshortener.shortener.controller.UrlController;
import io.portfolio.urlshortener.shortener.dto.CreateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UpdateUrlRequest;
import io.portfolio.urlshortener.shortener.dto.UrlMetadataResponse;
import io.portfolio.urlshortener.shortener.dto.UrlResponse;
import io.portfolio.urlshortener.shortener.service.RedirectService;
import io.portfolio.urlshortener.shortener.service.UrlService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UrlController.class, properties = "app.public-listing.enabled=true")
@AutoConfigureMockMvc(addFilters = false)
class UrlControllerTest {

    private static final String LONG_URL = "https://example.com/x";
    private static final UrlResponse RESPONSE =
            new UrlResponse("abc123", "http://localhost:8080/abc123", LONG_URL, null, "tok123");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;
    @MockitoBean
    private RedirectService redirects;

    @ParameterizedTest
    @ValueSource(strings = {"/api/shorten", "/api/links"})
    void createReturns201WithBody(String path) throws Exception {
        when(urlService.create(any(), isNull(), any()))
                .thenReturn(new UrlService.CreationResult(RESPONSE, false));

        mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"" + LONG_URL + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortCode").value("abc123"))
                .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/abc123"))
                .andExpect(jsonPath("$.longUrl").value(LONG_URL))
                .andExpect(jsonPath("$.manageToken").value("tok123"));

        // The /api/urls aliases are gone: they bypassed the write rate limiter.
        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"" + LONG_URL + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void idempotentReplayReturns200() throws Exception {
        when(urlService.create(any(), eq("idem-1"), any()))
                .thenReturn(new UrlService.CreationResult(RESPONSE, true));

        mockMvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "idem-1")
                        .content("{\"longUrl\":\"" + LONG_URL + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value("abc123"));
    }

    @Test
    void validationErrorReturns400WithErrorBody() throws Exception {
        when(urlService.create(any(), isNull(), any()))
                .thenThrow(new ValidationException("longUrl must use http or https"));

        mockMvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"ftp://example.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("longUrl must use http or https"));
    }

    @Test
    void malformedJsonReturns400WithErrorBody() throws Exception {
        mockMvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void aliasConflictReturns409WithErrorBody() throws Exception {
        when(urlService.create(any(), isNull(), any()))
                .thenThrow(new AliasConflictException("my-alias"));

        mockMvc.perform(post("/api/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"" + LONG_URL + "\",\"customAlias\":\"my-alias\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void metadataReturns200() throws Exception {
        when(urlService.get("abc123")).thenReturn(new UrlMetadataResponse(
                "abc123", "http://localhost:8080/abc123", LONG_URL,
                Instant.parse("2026-07-01T00:00:00Z"), null, false));

        mockMvc.perform(get("/api/links/abc123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value("abc123"))
                .andExpect(jsonPath("$.longUrl").value(LONG_URL))
                .andExpect(jsonPath("$.customAlias").value(false));

        mockMvc.perform(get("/api/urls/abc123"))
                .andExpect(status().isNotFound());
    }

    @Test
    void metadataUnknownCodeReturns404WithErrorBody() throws Exception {
        when(urlService.get("nope")).thenThrow(new NotFoundException("nope"));

        mockMvc.perform(get("/api/links/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void updateReturns200WithUpdatedLink() throws Exception {
        UrlMetadataResponse updated = new UrlMetadataResponse(
                "abc123", "http://localhost:8080/abc123", "https://updated.com",
                Instant.parse("2026-07-01T00:00:00Z"), null, false);
        when(urlService.update(eq("abc123"), eq(new UpdateUrlRequest("https://updated.com", null, null)), eq("manage-tok"), any()))
                .thenReturn(updated);

        mockMvc.perform(put("/api/links/abc123")
                        .header("X-Manage-Token", "manage-tok")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\":\"https://updated.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shortCode").value("abc123"))
                .andExpect(jsonPath("$.longUrl").value("https://updated.com"));
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/links/abc123")
                        .header("X-Manage-Token", "manage-tok"))
                .andExpect(status().isNoContent());

        verify(urlService).delete(eq("abc123"), eq("manage-tok"), any());
    }

    @Test
    void listRecentReturnsPage() throws Exception {
        UrlMetadataResponse item = new UrlMetadataResponse(
                "abc123", "http://localhost:8080/abc123", LONG_URL,
                Instant.parse("2026-07-01T00:00:00Z"), null, false);
        when(urlService.listRecent(any()))
                .thenReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get("/api/links?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].shortCode").value("abc123"));
    }

    // --- Redirect endpoint tests ---

    @Test
    void knownCodeReturns302WithLocationAndNoBody() throws Exception {
        when(redirects.follow(eq("abc123"), any(), any(), any())).thenReturn(LONG_URL);

        mockMvc.perform(get("/abc123")
                        .header("Referer", "https://ref.example")
                        .header("User-Agent", "TestUA/1.0")
                        .requestAttr("requestId", "req-42"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", LONG_URL))
                .andExpect(content().string(""));

        verify(redirects).follow("abc123", "https://ref.example", "TestUA/1.0", "req-42");
    }

    @Test
    void headAnswersLikeGetButIsNotAClick() throws Exception {
        when(redirects.resolve("abc123")).thenReturn(LONG_URL);

        mockMvc.perform(head("/abc123"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", LONG_URL));

        verify(redirects, never()).follow(any(), any(), any(), any());
    }

    @Test
    void unknownCodeReturns404WithErrorBody() throws Exception {
        when(redirects.follow(eq("nope404"), any(), any(), any()))
                .thenThrow(new NotFoundException("nope404"));

        mockMvc.perform(get("/nope404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void infraFailureReturns503WithErrorBody() throws Exception {
        when(redirects.follow(eq("abc123"), any(), any(), any()))
                .thenThrow(new InfraUnavailableException("db down"));

        mockMvc.perform(get("/abc123"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void pathsOutsideShortCodePatternDoNotHitTheRedirectHandler() throws Exception {
        // 33 chars exceeds {1,32}
        mockMvc.perform(get("/" + "a".repeat(33)))
                .andExpect(status().isNotFound());
        // dotted resource names don't match pattern
        mockMvc.perform(get("/favicon.ico"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(urlService);
    }
}
