package com.redis.storage;

import java.util.Arrays;

/**
 * Storage unit for key-value entries with optional expiration timestamp.
 */
public record RedisEntry(byte[] value, long expiryEpochMillis) {
    public static final long NO_EXPIRY = -1L;

    public RedisEntry(byte[] value) {
        this(value, NO_EXPIRY);
    }

    public boolean hasExpiry() {
        return expiryEpochMillis != NO_EXPIRY;
    }

    public boolean isExpired(long now) {
        return hasExpiry() && now >= expiryEpochMillis;
    }

    public boolean isExpired() {
        return isExpired(System.currentTimeMillis());
    }

    /**
     * Calculates the remaining TTL in seconds matching Redis specifications:
     * - Positive value: seconds remaining until expiry (rounded up).
     * - -1: persistent key with no expiration timeout set.
     * - -2: key does not exist or has expired.
     */
    public long getRemainingTtlSeconds(long now) {
        if (!hasExpiry()) {
            return -1L;
        }
        long diff = expiryEpochMillis - now;
        if (diff <= 0) {
            return -2L;
        }
        return (diff + 999) / 1000;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RedisEntry that)) return false;
        return expiryEpochMillis == that.expiryEpochMillis && Arrays.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        int result = Arrays.hashCode(value);
        result = 31 * result + Long.hashCode(expiryEpochMillis);
        return result;
    }
}
