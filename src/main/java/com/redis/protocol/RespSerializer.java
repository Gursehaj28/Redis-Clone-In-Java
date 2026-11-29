package com.redis.protocol;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Serializes RESP2 value types into raw bytes matching the Redis wire protocol.
 */
public class RespSerializer {
    public static final byte[] CRLF = new byte[]{'\r', '\n'};

    public static final byte PREFIX_SIMPLE_STRING = '+';
    public static final byte PREFIX_ERROR = '-';
    public static final byte PREFIX_INTEGER = ':';
    public static final byte PREFIX_BULK_STRING = '$';
    public static final byte PREFIX_ARRAY = '*';

    private static final byte[] NULL_BULK_STRING = "$-1\r\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] NULL_ARRAY = "*-1\r\n".getBytes(StandardCharsets.US_ASCII);

    public static void serialize(RespValue value, OutputStream out) throws IOException {
        if (value == null) {
            out.write(NULL_BULK_STRING);
            return;
        }

        switch (value) {
            case RespSimpleString simpleString -> {
                out.write(PREFIX_SIMPLE_STRING);
                out.write(simpleString.value().getBytes(StandardCharsets.UTF_8));
                out.write(CRLF);
            }
            case RespError error -> {
                out.write(PREFIX_ERROR);
                out.write(error.message().getBytes(StandardCharsets.UTF_8));
                out.write(CRLF);
            }
            case RespInteger integer -> {
                out.write(PREFIX_INTEGER);
                out.write(Long.toString(integer.value()).getBytes(StandardCharsets.US_ASCII));
                out.write(CRLF);
            }
            case RespBulkString bulkString -> {
                if (bulkString.isNull()) {
                    out.write(NULL_BULK_STRING);
                } else {
                    out.write(PREFIX_BULK_STRING);
                    byte[] data = bulkString.data();
                    out.write(Integer.toString(data.length).getBytes(StandardCharsets.US_ASCII));
                    out.write(CRLF);
                    out.write(data);
                    out.write(CRLF);
                }
            }
            case RespArray array -> {
                if (array.isNull()) {
                    out.write(NULL_ARRAY);
                } else {
                    out.write(PREFIX_ARRAY);
                    out.write(Integer.toString(array.size()).getBytes(StandardCharsets.US_ASCII));
                    out.write(CRLF);
                    for (RespValue element : array.elements()) {
                        serialize(element, out);
                    }
                }
            }
        }
    }

    public static byte[] toByteArray(RespValue value) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            serialize(value, baos);
        } catch (IOException e) {
            throw new RuntimeException("Unexpected serialization error in ByteArrayOutputStream", e);
        }
        return baos.toByteArray();
    }
}
