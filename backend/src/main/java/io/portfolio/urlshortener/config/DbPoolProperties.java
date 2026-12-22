package io.portfolio.urlshortener.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * How the links pool (when sharding is off) and the analytics pool hold their connections.
 *
 * @param connectionTimeout longest wait for a connection
 * @param releaseWhenIdle   for a hosted database that sleeps when nobody uses it and bills or limits
 *                          the time it is awake (Neon). HikariCP keeps connections open and pings them
 *                          every two minutes, so such a database would never sleep.
 */
@ConfigurationProperties(prefix = "app.db-pool")
public record DbPoolProperties(
        @DefaultValue("1s") Duration connectionTimeout,
        @DefaultValue("false") boolean releaseWhenIdle) {

    /** Shorter than the five minutes after which Neon sleeps, so the pool never holds a connection it closed. */
    static final Duration IDLE_TIMEOUT = Duration.ofMinutes(4);
    /** At startup the database may be asleep and this process is still slow: keep trying. */
    static final Duration STARTUP_PATIENCE = Duration.ofMinutes(1);

    public void applyTo(HikariDataSource pool) {
        pool.setConnectionTimeout(connectionTimeout.toMillis());
        if (releaseWhenIdle) {
            pool.setMinimumIdle(0);
            pool.setIdleTimeout(IDLE_TIMEOUT.toMillis());
            pool.setKeepaliveTime(0);
            pool.setInitializationFailTimeout(STARTUP_PATIENCE.toMillis());
        }
    }
}
