package com.redis.storage;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Thread-safe in-memory key-value store backed by ConcurrentHashMap.
 * Supports both passive (lazy) and active (background sweep) key expiration.
 */
public class ConcurrentInMemoryStore implements RedisStore {
    private final ConcurrentHashMap<String, RedisEntry> storage = new ConcurrentHashMap<>();
    private final ScheduledExecutorService sweeperExecutor;
    private final boolean activeSweeperEnabled;

    public ConcurrentInMemoryStore() {
        this(true);
    }

    public ConcurrentInMemoryStore(boolean enableActiveSweeper) {
        this.activeSweeperEnabled = enableActiveSweeper;
        if (enableActiveSweeper) {
            this.sweeperExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "redis-ttl-sweeper");
                thread.setDaemon(true);
                return thread;
            });
            this.sweeperExecutor.scheduleAtFixedRate(this::sweepExpiredKeys, 100, 100, TimeUnit.MILLISECONDS);
        } else {
            this.sweeperExecutor = null;
        }
    }

    @Override
    public void set(String key, byte[] value, Long ttlMillis) {
        long expiry = (ttlMillis != null && ttlMillis > 0)
                ? System.currentTimeMillis() + ttlMillis
                : RedisEntry.NO_EXPIRY;
        storage.put(key, new RedisEntry(value, expiry));
    }

    @Override
    public byte[] get(String key) {
        RedisEntry entry = storage.get(key);
        if (entry == null) {
            return null;
        }

        long now = System.currentTimeMillis();
        if (entry.isExpired(now)) {
            // Lazy eviction: remove conditionally to ensure thread safety
            storage.remove(key, entry);
            return null;
        }
        return entry.value();
    }

    @Override
    public int del(String... keys) {
        if (keys == null || keys.length == 0) {
            return 0;
        }

        int count = 0;
        long now = System.currentTimeMillis();
        for (String key : keys) {
            RedisEntry entry = storage.remove(key);
            if (entry != null && !entry.isExpired(now)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public int exists(String... keys) {
        if (keys == null || keys.length == 0) {
            return 0;
        }

        int count = 0;
        long now = System.currentTimeMillis();
        for (String key : keys) {
            RedisEntry entry = storage.get(key);
            if (entry != null) {
                if (entry.isExpired(now)) {
                    storage.remove(key, entry);
                } else {
                    count++;
                }
            }
        }
        return count;
    }

    @Override
    public int expire(String key, long ttlSeconds) {
        long now = System.currentTimeMillis();
        if (ttlSeconds <= 0) {
            // Immediate deletion if TTL <= 0
            RedisEntry removed = storage.remove(key);
            return (removed != null && !removed.isExpired(now)) ? 1 : 0;
        }

        long newExpiry = now + (ttlSeconds * 1000L);
        AtomicBoolean updated = new AtomicBoolean(false);

        storage.computeIfPresent(key, (k, existing) -> {
            if (existing.isExpired(now)) {
                return null; // purge expired
            }
            updated.set(true);
            return new RedisEntry(existing.value(), newExpiry);
        });

        return updated.get() ? 1 : 0;
    }

    @Override
    public long ttl(String key) {
        RedisEntry entry = storage.get(key);
        if (entry == null) {
            return -2L;
        }

        long now = System.currentTimeMillis();
        if (entry.isExpired(now)) {
            storage.remove(key, entry);
            return -2L;
        }

        return entry.getRemainingTtlSeconds(now);
    }

    @Override
    public int size() {
        return storage.size();
    }

    @Override
    public void clear() {
        storage.clear();
    }

    /**
     * Active background sweep: iteratively samples and purges expired keys.
     * Can also be called directly in unit tests to test eviction without delay.
     *
     * @return count of evicted keys during this sweep
     */
    public int sweepExpiredKeys() {
        long now = System.currentTimeMillis();
        int evicted = 0;
        Iterator<Map.Entry<String, RedisEntry>> it = storage.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, RedisEntry> entry = it.next();
            if (entry.getValue().isExpired(now)) {
                it.remove();
                evicted++;
            }
        }
        return evicted;
    }

    @Override
    public void close() {
        if (sweeperExecutor != null && !sweeperExecutor.isShutdown()) {
            sweeperExecutor.shutdownNow();
            try {
                sweeperExecutor.awaitTermination(500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
