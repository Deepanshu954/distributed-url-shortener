package io.portfolio.urlshortener.shortener;

import java.util.Arrays;

/**
 * Base58 codec over the Bitcoin alphabet: digits and letters without the
 * look-alikes {@code 0} (zero), {@code O} (capital o), {@code I} (capital i) and
 * {@code l} (lower-case L), so short codes are easy to read aloud and retype.
 * Encodes non-negative longs (Snowflake IDs never use the sign bit).
 *
 * <p>Seven characters hold 58^7 ≈ 2.21 × 10^12 values, more than the 2^40 ≈
 * 1.10 × 10^12 IDs the generator can produce, so codes stay 7 characters long.
 */
public final class Base58 {

    static final String ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final int BASE = ALPHABET.length();
    private static final char ZERO = ALPHABET.charAt(0);
    /** ASCII → digit value, -1 for characters outside the alphabet. */
    private static final int[] DIGITS = new int[128];

    static {
        Arrays.fill(DIGITS, -1);
        for (int i = 0; i < BASE; i++) {
            DIGITS[ALPHABET.charAt(i)] = i;
        }
    }

    private Base58() {
    }

    public static String encode(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("Base58.encode requires a non-negative value: " + value);
        }
        if (value == 0) {
            return String.valueOf(ZERO);
        }
        char[] buffer = new char[11]; // Long.MAX_VALUE is 11 Base58 digits
        int pos = buffer.length;
        while (value > 0) {
            buffer[--pos] = ALPHABET.charAt((int) (value % BASE));
            value /= BASE;
        }
        return new String(buffer, pos, buffer.length - pos);
    }

    /**
     * Encodes {@code value} left-padded with the zero digit ({@code '1'}) to exactly
     * {@code length} characters. One-to-one: distinct values give distinct strings.
     *
     * @throws IllegalArgumentException if the value needs more than {@code length} characters
     */
    public static String encode(long value, int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("Base58.encode length must be positive: " + length);
        }
        String digits = encode(value);
        if (digits.length() > length) {
            throw new IllegalArgumentException(
                    "value " + value + " needs " + digits.length() + " Base58 characters, more than " + length);
        }
        return String.valueOf(ZERO).repeat(length - digits.length()) + digits;
    }

    public static long decode(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            throw new IllegalArgumentException("Base58.decode requires a non-empty string");
        }
        long value = 0;
        for (int i = 0; i < encoded.length(); i++) {
            char c = encoded.charAt(i);
            int digit = c < DIGITS.length ? DIGITS[c] : -1;
            if (digit < 0) {
                throw new IllegalArgumentException("invalid Base58 character: '" + c + "'");
            }
            value = Math.addExact(Math.multiplyExact(value, BASE), digit); // overflow → ArithmeticException
        }
        return value;
    }
}
