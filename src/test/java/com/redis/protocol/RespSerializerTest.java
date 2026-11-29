package com.redis.protocol;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RespSerializerTest {

    @Test
    @DisplayName("Should serialize simple string correctly")
    void testSerializeSimpleString() {
        byte[] bytes = RespSerializer.toByteArray(new RespSimpleString("OK"));
        assertThat(new String(bytes, StandardCharsets.UTF_8)).isEqualTo("+OK\r\n");

        byte[] pongBytes = RespSerializer.toByteArray(RespSimpleString.PONG);
        assertThat(new String(pongBytes, StandardCharsets.UTF_8)).isEqualTo("+PONG\r\n");
    }

    @Test
    @DisplayName("Should serialize error correctly")
    void testSerializeError() {
        byte[] bytes = RespSerializer.toByteArray(new RespError("ERR unknown command"));
        assertThat(new String(bytes, StandardCharsets.UTF_8)).isEqualTo("-ERR unknown command\r\n");
    }

    @Test
    @DisplayName("Should serialize integers correctly")
    void testSerializeInteger() {
        assertThat(new String(RespSerializer.toByteArray(new RespInteger(0)), StandardCharsets.UTF_8))
                .isEqualTo(":0\r\n");
        assertThat(new String(RespSerializer.toByteArray(new RespInteger(1000)), StandardCharsets.UTF_8))
                .isEqualTo(":1000\r\n");
        assertThat(new String(RespSerializer.toByteArray(new RespInteger(-42)), StandardCharsets.UTF_8))
                .isEqualTo(":-42\r\n");
    }

    @Test
    @DisplayName("Should serialize bulk strings correctly including null and empty")
    void testSerializeBulkString() {
        // Standard bulk string
        byte[] helloBytes = RespSerializer.toByteArray(RespBulkString.of("hello"));
        assertThat(new String(helloBytes, StandardCharsets.UTF_8)).isEqualTo("$5\r\nhello\r\n");

        // Empty bulk string
        byte[] emptyBytes = RespSerializer.toByteArray(RespBulkString.of(""));
        assertThat(new String(emptyBytes, StandardCharsets.UTF_8)).isEqualTo("$0\r\n\r\n");

        // Null bulk string
        byte[] nullBytes = RespSerializer.toByteArray(RespBulkString.NULL);
        assertThat(new String(nullBytes, StandardCharsets.UTF_8)).isEqualTo("$-1\r\n");
    }

    @Test
    @DisplayName("Should serialize arrays correctly including nested and null arrays")
    void testSerializeArray() {
        // Array of two bulk strings: ["ECHO", "hello"]
        RespArray commandArray = new RespArray(List.of(
                RespBulkString.of("ECHO"),
                RespBulkString.of("hello")
        ));
        byte[] bytes = RespSerializer.toByteArray(commandArray);
        assertThat(new String(bytes, StandardCharsets.UTF_8))
                .isEqualTo("*2\r\n$4\r\nECHO\r\n$5\r\nhello\r\n");

        // Empty array
        byte[] emptyBytes = RespSerializer.toByteArray(RespArray.EMPTY);
        assertThat(new String(emptyBytes, StandardCharsets.UTF_8)).isEqualTo("*0\r\n");

        // Null array
        byte[] nullBytes = RespSerializer.toByteArray(RespArray.NULL);
        assertThat(new String(nullBytes, StandardCharsets.UTF_8)).isEqualTo("*-1\r\n");

        // Mixed nested array
        RespArray nestedArray = new RespArray(List.of(
                new RespInteger(1),
                new RespArray(List.of(new RespSimpleString("inner")))
        ));
        byte[] nestedBytes = RespSerializer.toByteArray(nestedArray);
        assertThat(new String(nestedBytes, StandardCharsets.UTF_8))
                .isEqualTo("*2\r\n:1\r\n*1\r\n+inner\r\n");
    }
}
