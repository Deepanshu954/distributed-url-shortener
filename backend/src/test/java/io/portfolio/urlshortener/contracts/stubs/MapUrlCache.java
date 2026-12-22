package io.portfolio.urlshortener.contracts.stubs;

import io.portfolio.urlshortener.contracts.UrlCache;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory cache for tests. Entries do not expire; the TTL they were given is kept for assertions. */
public class MapUrlCache implements UrlCache {

    private static final String MISSING = "__NOT_FOUND__";
    public final Map<String, String> values = new ConcurrentHashMap<>();
    public final Map<String, Duration> ttls = new ConcurrentHashMap<>();
    private final Set<String> locks = ConcurrentHashMap.newKeySet();

    @Override
    public CacheResult get(String shortCode) {
        String value = values.get(shortCode);
        if (value == null) {
            return new Miss();
        }
        return value.equals(MISSING) ? new NegativeHit() : new Hit(value);
    }

    @Override
    public void put(String shortCode, String longUrl, Duration ttl) {
        values.put(shortCode, longUrl);
        ttls.put(shortCode, ttl);
    }

    @Override
    public void putIfAbsent(String shortCode, String longUrl, Duration ttl) {
        if (values.putIfAbsent(shortCode, longUrl) == null) {
            ttls.put(shortCode, ttl);
        }
    }

    @Override
    public void putNegative(String shortCode) {
        values.put(shortCode, MISSING);
    }

    @Override
    public void putNegativeIfAbsent(String shortCode) {
        values.putIfAbsent(shortCode, MISSING);
    }

    @Override
    public boolean tryLock(String shortCode) {
        return locks.add(shortCode);
    }

    @Override
    public void unlock(String shortCode) {
        locks.remove(shortCode);
    }
}
