package io.portfolio.urlshortener.shortener;

/**
 * Turns a 40-bit {@link SnowflakeIdGenerator} ID into a fixed-length Base58
 * short code, and back.
 *
 * <p>The ID is first passed through a keyed 4-round Feistel permutation over
 * the 40-bit space. A Feistel network is a bijection by construction, so:
 * <ul>
 *   <li>distinct IDs always give distinct codes — no collisions, no retries;</li>
 *   <li>consecutive IDs give unrelated-looking codes, so links can't be enumerated
 *       by incrementing a code (obfuscation only — the key is not a secret).</li>
 * </ul>
 * 2^40 ≈ 1.10 trillion &lt; 58^7 ≈ 2.21 trillion, so 7 characters always suffice.
 */
public final class ShortCodeCodec {

    /** Fewest Base58 characters that hold every {@value SnowflakeIdGenerator#ID_BITS}-bit value. */
    public static final int MIN_LENGTH = 7;

    private static final int HALF_BITS = SnowflakeIdGenerator.ID_BITS / 2; // 20
    private static final long HALF_MASK = (1L << HALF_BITS) - 1;
    private static final long ID_MASK = (1L << SnowflakeIdGenerator.ID_BITS) - 1;
    private static final long[] ROUND_KEYS = {0x9E3779B9L, 0x7F4A7C15L, 0x85EBCA6BL, 0xC2B2AE35L};

    private final int length;

    public ShortCodeCodec(int length) {
        if (length < MIN_LENGTH) {
            throw new IllegalArgumentException("app.shortener.code-length must be at least " + MIN_LENGTH
                    + " to hold " + SnowflakeIdGenerator.ID_BITS + "-bit IDs, but was " + length);
        }
        this.length = length;
    }

    public int length() {
        return length;
    }

    public String encode(long id) {
        if ((id & ~ID_MASK) != 0) {
            throw new IllegalArgumentException("id must fit in " + SnowflakeIdGenerator.ID_BITS + " bits: " + id);
        }
        return Base58.encode(permute(id), length);
    }

    /** Inverse of {@link #encode}: recovers the ID from a generated code. */
    public long decode(String code) {
        return unpermute(Base58.decode(code));
    }

    static long permute(long value) {
        long left = value >>> HALF_BITS;
        long right = value & HALF_MASK;
        for (long key : ROUND_KEYS) {
            long next = left ^ round(right, key);
            left = right;
            right = next;
        }
        return (left << HALF_BITS) | right;
    }

    static long unpermute(long value) {
        long left = value >>> HALF_BITS;
        long right = value & HALF_MASK;
        for (int i = ROUND_KEYS.length - 1; i >= 0; i--) {
            long previous = right ^ round(left, ROUND_KEYS[i]);
            right = left;
            left = previous;
        }
        return (left << HALF_BITS) | right;
    }

    /** Round function: any deterministic mix works — Feistel invertibility doesn't depend on it. */
    private static long round(long half, long key) {
        long x = (half ^ key) * 0x2545F4914F6CDD1DL;
        return (x ^ (x >>> 29)) & HALF_MASK;
    }
}
