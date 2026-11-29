package com.redis.protocol;

import java.util.Collections;
import java.util.List;

/**
 * RESP Array (type prefix '*').
 * Format: *<count>\r\n<element 1>...<element N> (or *-1\r\n for null array)
 */
public record RespArray(List<RespValue> elements) implements RespValue {
    public static final RespArray NULL = new RespArray(null);
    public static final RespArray EMPTY = new RespArray(Collections.emptyList());

    public boolean isNull() {
        return elements == null;
    }

    public int size() {
        return elements == null ? 0 : elements.size();
    }

    public RespValue get(int index) {
        if (elements == null) {
            throw new IndexOutOfBoundsException("Cannot get element from null RespArray");
        }
        return elements.get(index);
    }
}
