package io.portfolio.urlshortener;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Two databases, two JPA setups (ADR-010): links in {@code ShardJpaConfig}, click statistics in
 * {@code AnalyticsDbConfig}. Keep this class annotation-light: {@code @WebMvcTest} slices use it
 * as the context root, so anything added here loads in every web test.
 */
@SpringBootApplication(exclude = {
        org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration.class
})
@ConfigurationPropertiesScan
@EnableScheduling
public class UrlShortenerApplication {

    public static void main(String[] args) {
        SpringApplication.run(UrlShortenerApplication.class, args);
    }
}
