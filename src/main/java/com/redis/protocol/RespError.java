package com.redis.protocol;

import java.util.Objects;

/**
 * RESP Error (type prefix '-').
 * Format: -<error_message>\r\n (typically -ERR <message>\r\n)
 */
public record RespError(String message) implements RespValue {
    public RespError {
        Objects.requireNonNull(message, "Error message cannot be null");
    }

    public static RespError err(String message) {
        if (message.startsWith("ERR ") || message.startsWith("WRONGTYPE ")) {
            return new RespError(message);
        }
        return new RespError("ERR " + message);
    }
}
