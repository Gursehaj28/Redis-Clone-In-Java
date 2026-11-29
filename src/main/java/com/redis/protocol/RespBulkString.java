package com.redis.protocol;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * RESP Bulk String (type prefix '$').
 * Format: $<length>\r\n<data>\r\n (or $-1\r\n for null bulk string)
 */
public record RespBulkString(byte[] data) implements RespValue {
    public static final RespBulkString NULL = new RespBulkString(null);

    public static RespBulkString of(String text) {
        if (text == null) {
            return NULL;
        }
        return new RespBulkString(text.getBytes(StandardCharsets.UTF_8));
    }

    public boolean isNull() {
        return data == null;
    }

    public String asUtf8String() {
        return data == null ? null : new String(data, StandardCharsets.UTF_8);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RespBulkString that)) return false;
        return Arrays.equals(data, that.data);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(data);
    }

    @Override
    public String toString() {
        if (data == null) {
            return "RespBulkString(null)";
        }
        return "RespBulkString(\"" + asUtf8String() + "\")";
    }
}
