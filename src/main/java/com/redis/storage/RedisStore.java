package com.redis.storage;

/**
 * Interface contract for the Redis in-memory storage engine.
 */
public interface RedisStore extends AutoCloseable {

    /**
     * Stores a key-value pair with an optional time-to-live.
     *
     * @param key       the key
     * @param value     the value bytes
     * @param ttlMillis optional TTL in milliseconds, or null/negative for no expiry
     */
    void set(String key, byte[] value, Long ttlMillis);

    default void set(String key, byte[] value) {
        set(key, value, null);
    }

    /**
     * Retrieves the value bytes for the given key.
     * Returns null if key does not exist or has expired.
     */
    byte[] get(String key);

    /**
     * Deletes one or more keys.
     *
     * @return the number of keys that were removed
     */
    int del(String... keys);

    /**
     * Checks the existence of one or more keys.
     * Expired keys are treated as non-existent.
     *
     * @return the count of keys that exist
     */
    int exists(String... keys);

    /**
     * Sets a timeout on a key.
     *
     * @param key        the key
     * @param ttlSeconds timeout in seconds
     * @return 1 if timeout was set, 0 if key does not exist or has expired
     */
    int expire(String key, long ttlSeconds);

    /**
     * Returns the remaining time to live in seconds:
     * - positive integer: remaining seconds
     * - -1: key exists but has no expiration
     * - -2: key does not exist or has expired
     */
    long ttl(String key);

    /**
     * Returns the number of currently stored entries (active or not yet swept).
     */
    int size();

    /**
     * Purges all keys from the store.
     */
    void clear();

    @Override
    void close();
}
