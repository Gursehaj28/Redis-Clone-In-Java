package com.redis.protocol;

/**
 * Marker interface for all RESP2 data types.
 */
public sealed interface RespValue permits
        RespSimpleString,
        RespError,
        RespInteger,
        RespBulkString,
        RespArray {
}
