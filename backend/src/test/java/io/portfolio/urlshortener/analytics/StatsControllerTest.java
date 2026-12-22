package io.portfolio.urlshortener.analytics;

import io.portfolio.urlshortener.analytics.controller.StatsController;
import io.portfolio.urlshortener.analytics.dto.StatsResponse;
import io.portfolio.urlshortener.analytics.service.AnalyticsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StatsController.class)
@AutoConfigureMockMvc(addFilters = false)
class StatsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;

    @Test
    void getStats_existing_returnsStats() throws Exception {
        when(analyticsService.getStats("mycode"))
                .thenReturn(new StatsResponse("mycode", 5, Instant.now(), "https://google.com",
                        List.of(new StatsResponse.Day(LocalDate.parse("2026-12-21"), 5))));

        mockMvc.perform(get("/api/links/mycode/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount").value(5))
                .andExpect(jsonPath("$.shortCode").value("mycode"))
                .andExpect(jsonPath("$.lastReferrer").value("https://google.com"))
                .andExpect(jsonPath("$.daily[0].day").value("2026-12-21"))
                .andExpect(jsonPath("$.daily[0].clicks").value(5));

        mockMvc.perform(get("/api/urls/mycode/stats"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getStats_noClicksYet_returnsZeroStats() throws Exception {
        when(analyticsService.getStats("newcode"))
                .thenReturn(new StatsResponse("newcode", 0, null, null, List.of()));

        mockMvc.perform(get("/api/links/newcode/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount").value(0))
                .andExpect(jsonPath("$.shortCode").value("newcode"));
    }

    @Test
    void clickIngestionEndpointIsGone() throws Exception {
        mockMvc.perform(post("/api/links/mycode/stats/click"))
                .andExpect(status().isNotFound());
    }
}
