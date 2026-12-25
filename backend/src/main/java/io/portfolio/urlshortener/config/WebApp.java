package io.portfolio.urlshortener.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

/**
 * Serves the web app from this server when {@code app.web-dir} names a folder with its build, so one
 * address has everything: the pages, the API and the short links (ADR-013). The live demo runs like
 * this. Docker Compose leaves the setting out, because nginx serves the pages there.
 */
@Component
@ConditionalOnProperty("app.web-dir")
public class WebApp implements WebMvcConfigurer {

    /** For files with a hash of their content in the name: a new version gets a new name. */
    private static final CacheControl FOREVER = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

    private final String root;
    /** Folders with an index.html of their own. */
    private final List<String> sections;
    private final String notFoundPage;

    public WebApp(@Value("${app.web-dir}") Path dir) throws IOException {
        if (!Files.isRegularFile(dir.resolve("index.html"))) {
            throw new IllegalStateException("app.web-dir holds no web app (no index.html): " + dir.toAbsolutePath());
        }
        this.root = dir.toUri().toString();
        try (Stream<Path> children = Files.list(dir)) {
            this.sections = children.filter(child -> Files.isRegularFile(child.resolve("index.html")))
                    .map(child -> child.getFileName().toString())
                    .toList();
        }
        this.notFoundPage = Files.readString(dir.resolve("404.html"));
    }

    /** What a person sees who follows a link that does not exist. */
    public String notFoundPage() {
        return notFoundPage;
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Before the controllers: a section's name also looks like a short code.
        registry.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registry.addViewController("/").setViewName("forward:/index.html");
        for (String section : sections) {
            String path = "/" + section;
            registry.addRedirectViewController(path, path + "/").setStatusCode(HttpStatus.FOUND);
            registry.addViewController(path + "/").setViewName("forward:" + path + "/index.html");
        }
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        addAssets(registry, "assets/");
        sections.forEach(section -> addAssets(registry, section + "/assets/"));
        registry.addResourceHandler("/**")
                .addResourceLocations(root, "classpath:/static/")
                .setCacheControl(CacheControl.noCache()); // ask each time, answered with 304 if unchanged
    }

    private void addAssets(ResourceHandlerRegistry registry, String folder) {
        registry.addResourceHandler("/" + folder + "**").addResourceLocations(root + folder).setCacheControl(FOREVER);
    }
}
