package io.portfolio.urlshortener.config;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;

import javax.sql.DataSource;
import java.sql.Connection;

import static org.assertj.core.api.Assertions.assertThat;

class DbPoolPropertiesTest {

    private final ApplicationContextRunner app = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(ShardJpaConfig.class, AnalyticsDbConfig.class);

    @Test
    void bothPoolsGiveUpAfterOneSecondByDefault() {
        app.run(context -> assertThat(context.getBeansOfType(DataSource.class).values())
                .hasSize(2)
                .allSatisfy(ds -> assertThat(((HikariDataSource) ds).getConnectionTimeout()).isEqualTo(1000)));
    }

    @Test
    void bothPoolsLetASleepingDatabaseSleep() {
        app.withPropertyValues("DB_RELEASE_WHEN_IDLE=true", "DB_CONNECTION_TIMEOUT=5s")
                .run(context -> assertThat(context.getBeansOfType(DataSource.class).values())
                        .hasSize(2)
                        .allSatisfy(ds -> {
                            HikariDataSource pool = (HikariDataSource) ds;
                            try (Connection connection = pool.getConnection()) {
                                assertThat(connection.isValid(1)).isTrue();
                            }
                            assertThat(pool.getConnectionTimeout()).isEqualTo(5000);
                            assertThat(pool.getMinimumIdle()).isZero();
                            assertThat(pool.getKeepaliveTime()).isZero();
                            assertThat(pool.getIdleTimeout()).isLessThan(5 * 60 * 1000);
                        }));
    }
}
