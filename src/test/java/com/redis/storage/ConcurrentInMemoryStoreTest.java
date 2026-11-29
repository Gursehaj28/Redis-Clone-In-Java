package com.redis.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrentInMemoryStoreTest {

    private ConcurrentInMemoryStore store;

    @BeforeEach
    void setUp() {
        store = new ConcurrentInMemoryStore(false); // disable background thread by default for controlled tests
    }

    @AfterEach
    void tearDown() {
        if (store != null) {
            store.close();
        }
    }

    @Test
    @DisplayName("Should perform basic SET, GET, and DEL operations")
    void testBasicCrud() {
        byte[] val = "hello".getBytes(StandardCharsets.UTF_8);
        store.set("key1", val);

        assertThat(store.get("key1")).isEqualTo(val);
        assertThat(store.exists("key1")).isEqualTo(1);
        assertThat(store.size()).isEqualTo(1);

        int deleted = store.del("key1");
        assertThat(deleted).isEqualTo(1);
        assertThat(store.get("key1")).isNull();
        assertThat(store.exists("key1")).isEqualTo(0);
        assertThat(store.size()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should handle multiple keys in DEL and EXISTS")
    void testMultiKeyOperations() {
        store.set("a", "1".getBytes(StandardCharsets.UTF_8));
        store.set("b", "2".getBytes(StandardCharsets.UTF_8));
        store.set("c", "3".getBytes(StandardCharsets.UTF_8));

        assertThat(store.exists("a", "b", "c", "d")).isEqualTo(3);
        int deleted = store.del("a", "b", "nonexistent");
        assertThat(deleted).isEqualTo(2);

        assertThat(store.exists("a", "b")).isEqualTo(0);
        assertThat(store.exists("c")).isEqualTo(1);
    }

    @Test
    @DisplayName("Should passively evict expired keys on GET and EXISTS")
    void testPassiveExpiration() throws Exception {
        store.set("temp", "value".getBytes(StandardCharsets.UTF_8), 50L); // 50ms TTL

        assertThat(store.get("temp")).isNotNull();
        assertThat(store.exists("temp")).isEqualTo(1);

        Thread.sleep(70); // Wait for expiration

        // Access triggers passive eviction
        assertThat(store.get("temp")).isNull();
        assertThat(store.exists("temp")).isEqualTo(0);
        assertThat(store.size()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should handle EXPIRE and TTL commands correctly")
    void testExpireAndTtl() throws Exception {
        store.set("k", "v".getBytes(StandardCharsets.UTF_8));
        assertThat(store.ttl("k")).isEqualTo(-1L); // persistent

        // Non-existent key TTL
        assertThat(store.ttl("ghost")).isEqualTo(-2L);

        // Set expire to 3 seconds
        int updated = store.expire("k", 3);
        assertThat(updated).isEqualTo(1);
        long ttl = store.ttl("k");
        assertThat(ttl).isBetween(1L, 3L);

        // Expire on non-existent key returns 0
        assertThat(store.expire("nonexistent", 10)).isEqualTo(0);

        // Expire with <= 0 seconds should delete the key
        int deletedViaExpire = store.expire("k", 0);
        assertThat(deletedViaExpire).isEqualTo(1);
        assertThat(store.get("k")).isNull();
        assertThat(store.ttl("k")).isEqualTo(-2L);
    }

    @Test
    @DisplayName("Should actively evict expired keys via background sweeper")
    void testActiveSweeper() throws Exception {
        // Create store with active background sweeper enabled
        try (ConcurrentInMemoryStore activeStore = new ConcurrentInMemoryStore(true)) {
            activeStore.set("sweep1", "val".getBytes(StandardCharsets.UTF_8), 40L);
            activeStore.set("sweep2", "val".getBytes(StandardCharsets.UTF_8), 40L);
            activeStore.set("persist", "val".getBytes(StandardCharsets.UTF_8));

            assertThat(activeStore.size()).isEqualTo(3);

            // Wait 250ms for background sweeper (runs every 100ms) to trigger
            Thread.sleep(250);

            // Without querying sweep1 or sweep2, active sweeper should have purged them
            assertThat(activeStore.size()).isEqualTo(1);
            assertThat(activeStore.get("persist")).isNotNull();
        }
    }

    @Test
    @DisplayName("Should support high-concurrency read/write operations without race conditions")
    void testConcurrentAccess() throws Exception {
        int threads = 10;
        int operationsPerThread = 500;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        AtomicInteger writeSuccesses = new AtomicInteger();

        for (int t = 0; t < threads; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    for (int i = 0; i < operationsPerThread; i++) {
                        String key = "thread-" + threadId + "-key-" + i;
                        byte[] val = ("val-" + i).getBytes(StandardCharsets.UTF_8);
                        store.set(key, val);
                        writeSuccesses.incrementAndGet();

                        byte[] retrieved = store.get(key);
                        assertThat(retrieved).isEqualTo(val);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();
        assertThat(completed).isTrue();
        assertThat(writeSuccesses.get()).isEqualTo(threads * operationsPerThread);
        assertThat(store.size()).isEqualTo(threads * operationsPerThread);
    }
}
