package com.redis.protocol;

/**
 * RESP Integer (type prefix ':').
 * Format: :<signed 64-bit integer>\r\n
 */
public record RespInteger(long value) implements RespValue {
    public static final RespInteger ZERO = new RespInteger(0);
    public static final RespInteger ONE = new RespInteger(1);
    public static final RespInteger NEG_ONE = new RespInteger(-1);
    public static final RespInteger NEG_TWO = new RespInteger(-2);
}
