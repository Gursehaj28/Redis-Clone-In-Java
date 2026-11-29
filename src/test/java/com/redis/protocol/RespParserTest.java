package com.redis.protocol;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RespParserTest {

    private RespValue parseString(String input) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8));
        return RespParser.parse(bais);
    }

    @Test
    @DisplayName("Should parse simple string")
    void testParseSimpleString() throws Exception {
        RespValue value = parseString("+OK\r\n");
        assertThat(value).isInstanceOf(RespSimpleString.class);
        assertThat(((RespSimpleString) value).value()).isEqualTo("OK");
    }

    @Test
    @DisplayName("Should parse error")
    void testParseError() throws Exception {
        RespValue value = parseString("-ERR unknown command 'FOO'\r\n");
        assertThat(value).isInstanceOf(RespError.class);
        assertThat(((RespError) value).message()).isEqualTo("ERR unknown command 'FOO'");
    }

    @Test
    @DisplayName("Should parse integer")
    void testParseInteger() throws Exception {
        RespValue val1 = parseString(":100\r\n");
        assertThat(val1).isEqualTo(new RespInteger(100));

        RespValue val2 = parseString(":-42\r\n");
        assertThat(val2).isEqualTo(new RespInteger(-42));
    }

    @Test
    @DisplayName("Should parse bulk strings including empty and null")
    void testParseBulkString() throws Exception {
        // Standard bulk string
        RespValue helloVal = parseString("$5\r\nhello\r\n");
        assertThat(helloVal).isEqualTo(RespBulkString.of("hello"));

        // Empty bulk string
        RespValue emptyVal = parseString("$0\r\n\r\n");
        assertThat(emptyVal).isEqualTo(RespBulkString.of(""));

        // Null bulk string
        RespValue nullVal = parseString("$-1\r\n");
        assertThat(nullVal).isEqualTo(RespBulkString.NULL);
    }

    @Test
    @DisplayName("Should parse RESP command array (standard redis-cli format)")
    void testParseArray() throws Exception {
        String input = "*3\r\n$3\r\nSET\r\n$3\r\nfoo\r\n$3\r\nbar\r\n";
        RespValue value = parseString(input);

        assertThat(value).isInstanceOf(RespArray.class);
        RespArray array = (RespArray) value;
        assertThat(array.size()).isEqualTo(3);
        assertThat(array.get(0)).isEqualTo(RespBulkString.of("SET"));
        assertThat(array.get(1)).isEqualTo(RespBulkString.of("foo"));
        assertThat(array.get(2)).isEqualTo(RespBulkString.of("bar"));
    }

    @Test
    @DisplayName("Should parse empty and null array")
    void testParseEmptyAndNullArray() throws Exception {
        RespValue empty = parseString("*0\r\n");
        assertThat(empty).isEqualTo(RespArray.EMPTY);

        RespValue nullArray = parseString("*-1\r\n");
        assertThat(nullArray).isEqualTo(RespArray.NULL);
    }

    @Test
    @DisplayName("Should parse inline command as an array of bulk strings")
    void testParseInlineCommand() throws Exception {
        RespValue value = parseString("PING\r\n");
        assertThat(value).isInstanceOf(RespArray.class);
        RespArray array = (RespArray) value;
        assertThat(array.size()).isEqualTo(1);
        assertThat(array.get(0)).isEqualTo(RespBulkString.of("PING"));

        RespValue setCmd = parseString("SET mykey 12345\r\n");
        assertThat(setCmd).isInstanceOf(RespArray.class);
        RespArray setArray = (RespArray) setCmd;
        assertThat(setArray.size()).isEqualTo(3);
        assertThat(setArray.get(0)).isEqualTo(RespBulkString.of("SET"));
        assertThat(setArray.get(1)).isEqualTo(RespBulkString.of("mykey"));
        assertThat(setArray.get(2)).isEqualTo(RespBulkString.of("12345"));
    }

    @Test
    @DisplayName("Should return null on clean EOF")
    void testCleanEof() throws Exception {
        ByteArrayInputStream emptyStream = new ByteArrayInputStream(new byte[0]);
        RespValue value = RespParser.parse(emptyStream);
        assertThat(value).isNull();
    }

    @Test
    @DisplayName("Should roundtrip serialize and parse for all types")
    void testRoundTrip() throws Exception {
        List<RespValue> values = List.of(
                new RespSimpleString("PONG"),
                new RespError("ERR syntax error"),
                new RespInteger(99999),
                RespBulkString.of("redis-clone-value"),
                RespBulkString.NULL,
                new RespArray(List.of(RespBulkString.of("GET"), RespBulkString.of("key1")))
        );

        for (RespValue original : values) {
            byte[] serialized = RespSerializer.toByteArray(original);
            ByteArrayInputStream in = new ByteArrayInputStream(serialized);
            RespValue parsed = RespParser.parse(in);
            assertThat(parsed).isEqualTo(original);
        }
    }

    @Test
    @DisplayName("Should throw IOException on malformed integer or bulk string")
    void testMalformedInputs() {
        assertThatThrownBy(() -> parseString(":notANumber\r\n"))
                .isInstanceOf(IOException.class);

        assertThatThrownBy(() -> parseString("$5\r\nhelloNO_CRLF"))
                .isInstanceOf(IOException.class);

        assertThatThrownBy(() -> parseString("$-5\r\n"))
                .isInstanceOf(IOException.class);
    }
}
