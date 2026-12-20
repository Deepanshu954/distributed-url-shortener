package io.portfolio.urlshortener.shortener;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShortCodeCodecTest {

    private static final long MAX_ID = (1L << SnowflakeIdGenerator.ID_BITS) - 1;
    private final ShortCodeCodec codec = new ShortCodeCodec(ShortCodeCodec.MIN_LENGTH);

    @Test
    void everyIdBecomesExactlySevenBase58Characters() {
        assertThat(codec.encode(0)).matches("[123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz]{7}");
        assertThat(codec.encode(MAX_ID)).matches("[123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz]{7}");
    }

    @Test
    void roundTripsRandomIds() {
        for (int i = 0; i < 10_000; i++) {
            long id = ThreadLocalRandom.current().nextLong(MAX_ID + 1);
            assertThat(codec.decode(codec.encode(id))).isEqualTo(id);
        }
    }

    @Test
    void permutationIsBijectiveOverTheFull40BitRange() {
        // Feistel networks are invertible, so permute is one-to-one; check the inverse
        // at the edges of the range too.
        for (long id : new long[]{0, 1, MAX_ID - 1, MAX_ID, 1L << 20, (1L << 20) - 1}) {
            long permuted = ShortCodeCodec.permute(id);
            assertThat(permuted).isBetween(0L, MAX_ID);
            assertThat(ShortCodeCodec.unpermute(permuted)).isEqualTo(id);
        }
    }

    @Test
    void consecutiveIdsGiveDistinctUnrelatedCodes() {
        Set<String> codes = new HashSet<>();
        long base = 123_456L << 12; // a realistic id: tick 123456, node 0
        for (int seq = 0; seq < 256; seq++) {
            codes.add(codec.encode(base + seq));
        }
        assertThat(codes).hasSize(256);

        String a = codec.encode(base);
        String b = codec.encode(base + 1);
        int differing = 0;
        for (int i = 0; i < a.length(); i++) {
            if (a.charAt(i) != b.charAt(i)) {
                differing++;
            }
        }
        assertThat(differing).as("neighbouring ids should not share most characters").isGreaterThanOrEqualTo(4);
    }

    @Test
    void rejectsIdsWiderThan40Bits() {
        assertThatThrownBy(() -> codec.encode(MAX_ID + 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> codec.encode(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsLengthsThatCannotHoldEveryId() {
        assertThatThrownBy(() -> new ShortCodeCodec(6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 7");
    }

    @Test
    void longerLengthsArePadded() {
        assertThat(new ShortCodeCodec(9).encode(MAX_ID)).hasSize(9);
    }
}
