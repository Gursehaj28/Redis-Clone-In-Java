package com.redis.protocol;

import java.util.Objects;

/**
 * RESP Simple String (type prefix '+').
 * Format: +<string>\r\n
 */
public record RespSimpleString(String value) implements RespValue {
    public static final RespSimpleString OK = new RespSimpleString("OK");
    public static final RespSimpleString PONG = new RespSimpleString("PONG");

    public RespSimpleString {
        Objects.requireNonNull(value, "Simple string value cannot be null");
    }
}
