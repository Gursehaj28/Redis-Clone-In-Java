package com.redis;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MainTest {

    @Test
    @DisplayName("Should return default port 6379 when no arguments are provided")
    void testDefaultPort() {
        int port = Main.parsePort(new String[0]);
        assertThat(port).isEqualTo(Main.DEFAULT_PORT);
    }

    @Test
    @DisplayName("Should return default port 6379 when args array is null")
    void testNullArgsPort() {
        int port = Main.parsePort(null);
        assertThat(port).isEqualTo(Main.DEFAULT_PORT);
    }

    @Test
    @DisplayName("Should parse custom port with --port flag")
    void testParseCustomPortDoubleDash() {
        int port = Main.parsePort(new String[]{"--port", "6380"});
        assertThat(port).isEqualTo(6380);
    }

    @Test
    @DisplayName("Should parse custom port with -p flag")
    void testParseCustomPortSingleDash() {
        int port = Main.parsePort(new String[]{"-p", "7000"});
        assertThat(port).isEqualTo(7000);
    }

    @Test
    @DisplayName("Should throw exception when port argument value is missing")
    void testMissingPortValue() {
        assertThatThrownBy(() -> Main.parsePort(new String[]{"--port"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing value for port argument");
    }

    @Test
    @DisplayName("Should throw exception when port is not a valid integer")
    void testNonNumericPort() {
        assertThatThrownBy(() -> Main.parsePort(new String[]{"--port", "abc"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid port number");
    }

    @Test
    @DisplayName("Should throw exception when port is out of valid TCP range")
    void testOutOfRangePort() {
        assertThatThrownBy(() -> Main.parsePort(new String[]{"--port", "70000"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Port must be between 1 and 65535");

        assertThatThrownBy(() -> Main.parsePort(new String[]{"-p", "0"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Port must be between 1 and 65535");
    }
}
