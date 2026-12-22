package io.portfolio.urlshortener.shortener;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NodeIdProviderTest {

    private final Map<String, String> leases = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void leasesLiveInAMap() {
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenAnswer(inv -> leases.putIfAbsent(inv.getArgument(0), inv.getArgument(1)) == null);
        // Both scripts start with "is it mine?"; only the renewal has a second argument.
        when(redis.execute(any(RedisScript.class), any(List.class), any(Object[].class))).thenAnswer(inv -> {
            String key = ((List<String>) inv.getArgument(1)).get(0);
            String me = inv.getArgument(2);
            boolean renewal = inv.getArguments().length == 4;
            String owner = leases.get(key);
            if (renewal) {
                if (owner != null && !owner.equals(me)) {
                    return 0L;
                }
                leases.put(key, me);
                return 1L;
            }
            return me.equals(owner) && leases.remove(key) != null ? 1L : 0L;
        });
    }

    private NodeIdProvider start(String configured) {
        NodeIdProvider node = new NodeIdProvider(configured, redis);
        node.acquire();
        return node;
    }

    @Test
    void sixteenAutomaticNodesGetSixteenDifferentNumbers() {
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < 16; i++) {
            ids.add(start("auto").nodeId());
        }
        assertThat(ids).hasSize(16).allMatch(id -> id >= 0 && id <= 15);
        assertThat(start("auto").nodeId()).isBetween(0L, 15L); // the 17th shares one
    }

    @Test
    void aStoppedNodeFreesItsNumber() {
        NodeIdProvider node = start("auto");
        assertThat(leases).hasSize(1);
        node.release();
        assertThat(leases).isEmpty();
    }

    @Test
    void aNodeThatLostItsLeaseTakesAnotherNumber() {
        NodeIdProvider node = start("auto");
        long before = node.nodeId();
        leases.put(NodeIdProvider.key(before), "someone else");
        node.renew();
        assertThat(node.nodeId()).isNotEqualTo(before);
        assertThat(leases).hasSize(2);
    }

    @Test
    void withoutRedisAnyNumberWillDo() {
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("down"));
        assertThat(start("auto").nodeId()).isBetween(0L, 15L);
    }

    @Test
    void aFixedNumberNeedsNoLease() {
        StringRedisTemplate untouched = mock(StringRedisTemplate.class);
        NodeIdProvider node = new NodeIdProvider("7", untouched);
        node.acquire();
        node.renew();
        assertThat(node.nodeId()).isEqualTo(7);
        verifyNoInteractions(untouched);
        assertThatThrownBy(() -> new NodeIdProvider("16", untouched)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NodeIdProvider("one", untouched)).isInstanceOf(IllegalArgumentException.class);
    }
}
