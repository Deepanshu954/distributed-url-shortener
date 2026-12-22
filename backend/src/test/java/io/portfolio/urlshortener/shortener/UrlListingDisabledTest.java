package io.portfolio.urlshortener.shortener;

import io.portfolio.urlshortener.shortener.controller.UrlController;
import io.portfolio.urlshortener.shortener.service.RedirectService;
import io.portfolio.urlshortener.shortener.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** By default nobody can list other people's links. */
@WebMvcTest(controllers = UrlController.class)
@AutoConfigureMockMvc(addFilters = false)
class UrlListingDisabledTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;
    @MockitoBean
    private RedirectService redirects;

    @Test
    void listingIsOffByDefault() throws Exception {
        mockMvc.perform(get("/api/links?page=0&size=10"))
                .andExpect(status().isNotFound());
        verify(urlService, never()).listRecent(any());
    }
}
