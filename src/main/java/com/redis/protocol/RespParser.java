package com.redis.protocol;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Stream-based RESP2 protocol parser.
 * Deserializes incoming bytes from an InputStream into typed RespValue instances.
 */
public class RespParser {

    /**
     * Parses the next RESP value from the input stream.
     *
     * @param in the input stream (should be buffered for performance)
     * @return the parsed RespValue, or null if end-of-stream (client disconnect)
     * @throws IOException if a protocol violation or stream read error occurs
     */
    public static RespValue parse(InputStream in) throws IOException {
        int firstByte = in.read();
        if (firstByte == -1) {
            return null; // Clean EOF
        }

        return switch (firstByte) {
            case RespSerializer.PREFIX_SIMPLE_STRING -> parseSimpleString(in);
            case RespSerializer.PREFIX_ERROR -> parseError(in);
            case RespSerializer.PREFIX_INTEGER -> parseInteger(in);
            case RespSerializer.PREFIX_BULK_STRING -> parseBulkString(in);
            case RespSerializer.PREFIX_ARRAY -> parseArray(in);
            default -> parseInlineCommand(firstByte, in);
        };
    }

    private static RespSimpleString parseSimpleString(InputStream in) throws IOException {
        String line = readLineAsString(in);
        return new RespSimpleString(line);
    }

    private static RespError parseError(InputStream in) throws IOException {
        String line = readLineAsString(in);
        return new RespError(line);
    }

    private static RespInteger parseInteger(InputStream in) throws IOException {
        String line = readLineAsString(in);
        try {
            long value = Long.parseLong(line);
            return new RespInteger(value);
        } catch (NumberFormatException e) {
            throw new IOException("Invalid RESP integer format: " + line, e);
        }
    }

    private static RespBulkString parseBulkString(InputStream in) throws IOException {
        String lengthStr = readLineAsString(in);
        int length;
        try {
            length = Integer.parseInt(lengthStr);
        } catch (NumberFormatException e) {
            throw new IOException("Invalid RESP bulk string length: " + lengthStr, e);
        }

        if (length == -1) {
            return RespBulkString.NULL;
        }
        if (length < -1) {
            throw new IOException("Invalid negative bulk string length: " + length);
        }

        byte[] data = new byte[length];
        readFully(in, data);
        readCrLf(in);
        return new RespBulkString(data);
    }

    private static RespArray parseArray(InputStream in) throws IOException {
        String countStr = readLineAsString(in);
        int count;
        try {
            count = Integer.parseInt(countStr);
        } catch (NumberFormatException e) {
            throw new IOException("Invalid RESP array count: " + countStr, e);
        }

        if (count == -1) {
            return RespArray.NULL;
        }
        if (count < -1) {
            throw new IOException("Invalid negative array count: " + count);
        }

        List<RespValue> elements = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            RespValue element = parse(in);
            if (element == null) {
                throw new EOFException("Unexpected EOF while parsing element " + i + " of array size " + count);
            }
            elements.add(element);
        }
        return new RespArray(elements);
    }

    /**
     * Parses inline commands (e.g., "PING\r\n" or "SET mykey hello\r\n")
     * sent by telnet or raw TCP clients.
     */
    private static RespArray parseInlineCommand(int firstByte, InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        baos.write(firstByte);

        int b;
        while ((b = in.read()) != -1) {
            if (b == '\r') {
                int next = in.read();
                if (next == '\n') {
                    break;
                } else if (next != -1) {
                    baos.write(b);
                    baos.write(next);
                }
            } else if (b == '\n') {
                break;
            } else {
                baos.write(b);
            }
        }

        String line = baos.toString(StandardCharsets.UTF_8).trim();
        if (line.isEmpty()) {
            return RespArray.EMPTY;
        }

        // Tokenize line respecting basic whitespace
        String[] tokens = line.split("\\s+");
        List<RespValue> list = new ArrayList<>(tokens.length);
        for (String token : tokens) {
            list.add(RespBulkString.of(token));
        }
        return new RespArray(list);
    }

    private static String readLineAsString(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\r') {
                int next = in.read();
                if (next == '\n') {
                    return baos.toString(StandardCharsets.UTF_8);
                } else if (next == -1) {
                    throw new EOFException("Unexpected EOF after CR in line");
                } else {
                    baos.write(b);
                    baos.write(next);
                }
            } else {
                baos.write(b);
            }
        }
        throw new EOFException("Unexpected EOF before CRLF line termination");
    }

    private static void readFully(InputStream in, byte[] buffer) throws IOException {
        int offset = 0;
        int remaining = buffer.length;
        while (remaining > 0) {
            int read = in.read(buffer, offset, remaining);
            if (read == -1) {
                throw new EOFException("Unexpected EOF while reading bulk string data: read " 
                        + offset + " of " + buffer.length + " bytes");
            }
            offset += read;
            remaining -= read;
        }
    }

    private static void readCrLf(InputStream in) throws IOException {
        int cr = in.read();
        int lf = in.read();
        if (cr != '\r' || lf != '\n') {
            throw new IOException("Protocol violation: expected CRLF after bulk string data, got: [" 
                    + cr + ", " + lf + "]");
        }
    }
}
