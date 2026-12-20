package io.portfolio.urlshortener.shortener;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Base58Test {

    @ParameterizedTest
    @CsvSource({
            "0, 1",
            "1, 2",
            "8, 9",
            "9, A",
            "32, Z",
            "33, a",
            "57, z",
            "58, 21",
            "3363, zz",
            "3364, 211",
            "9223372036854775807, NQm6nKp8qFC"  // Long.MAX_VALUE
    })
    void knownVectors(long value, String encoded) {
        assertThat(Base58.encode(value)).isEqualTo(encoded);
        assertThat(Base58.decode(encoded)).isEqualTo(value);
    }

    @Test
    void alphabetHasNoLookAlikeCharacters() {
        assertThat(Base58.ALPHABET).hasSize(58).doesNotContain("0", "O", "I", "l");
        assertThat(Base58.ALPHABET.chars().distinct().count()).isEqualTo(58);
    }

    @Test
    void sevenCharactersHoldEveryFortyBitId() {
        assertThat(Math.pow(58, 7)).isGreaterThan(Math.pow(2, SnowflakeIdGenerator.ID_BITS));
        assertThat(Math.pow(58, 6)).isLessThan(Math.pow(2, SnowflakeIdGenerator.ID_BITS));
        assertThat(Base58.encode((1L << SnowflakeIdGenerator.ID_BITS) - 1)).hasSize(7);
    }

    @Test
    void roundTripPropertyOverRandomLongs() {
        Random random = new Random(42);
        for (int i = 0; i < 10_000; i++) {
            long value = random.nextLong() & Long.MAX_VALUE; // non-negative
            assertThat(Base58.decode(Base58.encode(value))).isEqualTo(value);
        }
    }

    @Test
    void encodeRejectsNegative() {
        assertThatThrownBy(() -> Base58.encode(-1L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decodeRejectsCharactersOutsideTheAlphabet() {
        for (String bad : new String[]{"abc!", "ab c", "0abc", "Oabc", "Iabc", "labc", "abcé"}) {
            assertThatThrownBy(() -> Base58.decode(bad)).as(bad).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void decodeRejectsNullAndEmpty() {
        assertThatThrownBy(() -> Base58.decode(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base58.decode("")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decodeRejectsOverflow() {
        assertThatThrownBy(() -> Base58.decode("zzzzzzzzzzzzz")).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void fixedLengthEncodingPadsWithTheZeroDigit() {
        assertThat(Base58.encode(0L, 7)).isEqualTo("1111111");
        assertThat(Base58.encode(100L, 7)).hasSize(7).startsWith("11111");
        assertThat(Base58.decode(Base58.encode(12345L, 7))).isEqualTo(12345L);
        assertThatThrownBy(() -> Base58.encode(58L * 58 * 58, 3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base58.encode(1L, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
