package io.portfolio.urlshortener.contracts.stubs;

import io.portfolio.urlshortener.contracts.RateLimiter;
import org.springframework.stereotype.Component;

/** Allows everything. Used when {@code ratelimit.enabled=false} (local runs, load tests). */
@Component
public class AllowAllRateLimiter implements RateLimiter {

    @Override
    public RateLimitResult check(String key, String limiterName) {
        return RateLimitResult.allowedResult();
    }
}
