package com.redis.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class RedisEntryTest {

    @Test
    @DisplayName("Should correctly identify persistent entries (no expiry)")
    void testPersistentEntry() {
        RedisEntry entry = new RedisEntry("val".getBytes(StandardCharsets.UTF_8));
        assertThat(entry.hasExpiry()).isFalse();
        assertThat(entry.isExpired(System.currentTimeMillis())).isFalse();
        assertThat(entry.getRemainingTtlSeconds(System.currentTimeMillis())).isEqualTo(-1L);
    }

    @Test
    @DisplayName("Should detect expired and non-expired entries with timestamp")
    void testExpirationCheck() {
        long now = 1000000L;
        RedisEntry activeEntry = new RedisEntry("val".getBytes(StandardCharsets.UTF_8), now + 5000L);
        RedisEntry expiredEntry = new RedisEntry("val".getBytes(StandardCharsets.UTF_8), now - 1L);

        assertThat(activeEntry.isExpired(now)).isFalse();
        assertThat(activeEntry.getRemainingTtlSeconds(now)).isEqualTo(5L); // exactly 5000ms -> 5s

        assertThat(expiredEntry.isExpired(now)).isTrue();
        assertThat(expiredEntry.getRemainingTtlSeconds(now)).isEqualTo(-2L);
    }

    @Test
    @DisplayName("Should round up remaining TTL seconds according to Redis spec")
    void testTtlRounding() {
        long now = 1000000L;
        // 1200 ms remaining should round up to 2 seconds
        RedisEntry entry = new RedisEntry("val".getBytes(StandardCharsets.UTF_8), now + 1200L);
        assertThat(entry.getRemainingTtlSeconds(now)).isEqualTo(2L);

        // 100 ms remaining should round up to 1 second
        RedisEntry entry2 = new RedisEntry("val".getBytes(StandardCharsets.UTF_8), now + 100L);
        assertThat(entry2.getRemainingTtlSeconds(now)).isEqualTo(1L);
    }
}
