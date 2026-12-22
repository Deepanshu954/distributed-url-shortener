package io.portfolio.urlshortener.sharding;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.portfolio.urlshortener.shortener.NotFoundException;
import io.portfolio.urlshortener.shortener.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.CannotCreateTransactionException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** One database in trouble must not take the others down. Uses the breaker settings of application.yml. */
@SpringBootTest
class ShardBreakerTest {

    @Autowired
    private CircuitBreakerRegistry breakers;
    private HashRingShardRouter router;

    @BeforeEach
    void setUp() {
        breakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
        router = new HashRingShardRouter(new ConsistentHashRing(List.of("shard1"), 150), new SimpleMeterRegistry(), breakers);
    }

    private CircuitBreaker.State state(ShardContext.Mode mode) {
        return breakers.circuitBreaker(HashRingShardRouter.breakerName("shard1", mode)).getState();
    }

    private static String failIf(ShardContext.Mode broken) {
        if (ShardContext.current().orElseThrow().mode() == broken) {
            throw new CannotCreateTransactionException(broken + " is down");
        }
        return "value";
    }

    @Test
    void aDeadReplicaCostsNothingButItsOwnBreaker() {
        for (int i = 0; i < 200; i++) {
            assertThat(router.<String>executeRead("k", () -> failIf(ShardContext.Mode.REPLICA))).isEqualTo("value");
        }
        assertThat(router.<String>executeWrite("k", () -> "written")).isEqualTo("written");
        assertThat(state(ShardContext.Mode.REPLICA)).isEqualTo(CircuitBreaker.State.OPEN);
        assertThat(state(ShardContext.Mode.PRIMARY)).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void aDeadPrimaryStopsWritesButNotReads() {
        for (int i = 0; i < 20; i++) {
            assertThatThrownBy(() -> router.executeWrite("k", () -> failIf(ShardContext.Mode.PRIMARY)))
                    .isInstanceOf(CannotCreateTransactionException.class);
        }
        assertThatThrownBy(() -> router.executeWrite("k", () -> "written")).isInstanceOf(ShardUnavailableException.class);
        assertThat(router.<String>executeRead("k", () -> failIf(ShardContext.Mode.PRIMARY))).isEqualTo("value");
    }

    @Test
    void wrongRequestsDoNotCountAsDatabaseFailures() {
        for (int i = 0; i < 100; i++) {
            RuntimeException mistake = i % 2 == 0 ? new NotFoundException("x") : new UnauthorizedException("wrong token");
            assertThatThrownBy(() -> router.executeWrite("k", () -> {
                throw mistake;
            })).isSameAs(mistake);
        }
        assertThat(state(ShardContext.Mode.PRIMARY)).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void timeoutsCount() {
        for (int i = 0; i < 20; i++) {
            assertThatThrownBy(() -> router.executeWrite("k", () -> {
                throw new QueryTimeoutException("slow");
            })).isInstanceOf(QueryTimeoutException.class);
        }
        assertThat(state(ShardContext.Mode.PRIMARY)).isEqualTo(CircuitBreaker.State.OPEN);
    }
}
