package com.redis.command;

import com.redis.protocol.RespArray;
import com.redis.protocol.RespBulkString;
import com.redis.protocol.RespError;
import com.redis.protocol.RespInteger;
import com.redis.protocol.RespSimpleString;
import com.redis.protocol.RespValue;
import com.redis.storage.ConcurrentInMemoryStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CommandTest {

    private ConcurrentInMemoryStore store;
    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        store = new ConcurrentInMemoryStore(false);
        registry = new CommandRegistry();
    }

    @AfterEach
    void tearDown() {
        if (store != null) {
            store.close();
        }
    }

    private RespValue execute(String... tokens) {
        RespValue[] elements = new RespValue[tokens.length];
        for (int i = 0; i < tokens.length; i++) {
            elements[i] = RespBulkString.of(tokens[i]);
        }
        return registry.execute(new RespArray(List.of(elements)), store);
    }

    @Test
    @DisplayName("PING command should return PONG or echo argument")
    void testPingCommand() {
        // Without args
        RespValue r1 = execute("PING");
        assertThat(r1).isEqualTo(RespSimpleString.PONG);

        // Case insensitivity
        RespValue r2 = execute("ping");
        assertThat(r2).isEqualTo(RespSimpleString.PONG);

        // With echo message
        RespValue r3 = execute("PING", "Hello World");
        assertThat(r3).isEqualTo(RespBulkString.of("Hello World"));

        // Too many args
        RespValue r4 = execute("PING", "arg1", "arg2");
        assertThat(r4).isInstanceOf(RespError.class);
    }

    @Test
    @DisplayName("SET and GET commands should store and retrieve values")
    void testSetAndGetCommands() {
        RespValue setResp = execute("SET", "mykey", "myval");
        assertThat(setResp).isEqualTo(RespSimpleString.OK);

        RespValue getResp = execute("GET", "mykey");
        assertThat(getResp).isEqualTo(RespBulkString.of("myval"));

        // Non-existent key
        RespValue nilResp = execute("GET", "nonexistent");
        assertThat(nilResp).isEqualTo(RespBulkString.NULL);

        // Arity errors
        assertThat(execute("SET", "onlyKey")).isInstanceOf(RespError.class);
        assertThat(execute("GET")).isInstanceOf(RespError.class);
        assertThat(execute("GET", "k1", "k2")).isInstanceOf(RespError.class);
    }

    @Test
    @DisplayName("SET command with EX flag should set expiration timeout")
    void testSetWithExFlag() throws Exception {
        RespValue setResp = execute("SET", "expkey", "expval", "EX", "1");
        assertThat(setResp).isEqualTo(RespSimpleString.OK);

        RespValue ttlResp = execute("TTL", "expkey");
        assertThat(ttlResp).isInstanceOf(RespInteger.class);
        assertThat(((RespInteger) ttlResp).value()).isEqualTo(1L);

        // Invalid EX timeout
        assertThat(execute("SET", "k", "v", "EX", "abc")).isInstanceOf(RespError.class);
        assertThat(execute("SET", "k", "v", "EX", "0")).isInstanceOf(RespError.class);
        assertThat(execute("SET", "k", "v", "INVALID", "5")).isInstanceOf(RespError.class);
    }

    @Test
    @DisplayName("DEL command should remove keys and return count")
    void testDelCommand() {
        execute("SET", "k1", "v1");
        execute("SET", "k2", "v2");
        execute("SET", "k3", "v3");

        RespValue delResp = execute("DEL", "k1", "k2", "nonexistent");
        assertThat(delResp).isEqualTo(new RespInteger(2));

        assertThat(execute("GET", "k1")).isEqualTo(RespBulkString.NULL);
        assertThat(execute("GET", "k2")).isEqualTo(RespBulkString.NULL);
        assertThat(execute("GET", "k3")).isEqualTo(RespBulkString.of("v3"));

        // Arity error
        assertThat(execute("DEL")).isInstanceOf(RespError.class);
    }

    @Test
    @DisplayName("EXISTS command should report count of present keys")
    void testExistsCommand() {
        execute("SET", "k1", "v1");
        execute("SET", "k2", "v2");

        assertThat(execute("EXISTS", "k1")).isEqualTo(RespInteger.ONE);
        assertThat(execute("EXISTS", "k1", "k2", "ghost")).isEqualTo(new RespInteger(2));
        assertThat(execute("EXISTS", "ghost")).isEqualTo(RespInteger.ZERO);

        // Arity error
        assertThat(execute("EXISTS")).isInstanceOf(RespError.class);
    }

    @Test
    @DisplayName("EXPIRE and TTL commands should set and report TTL")
    void testExpireAndTtlCommands() {
        execute("SET", "item", "data");

        // Persistent key TTL is -1
        assertThat(execute("TTL", "item")).isEqualTo(RespInteger.NEG_ONE);

        // Nonexistent key TTL is -2
        assertThat(execute("TTL", "ghost")).isEqualTo(RespInteger.NEG_TWO);

        // Set expire
        assertThat(execute("EXPIRE", "item", "5")).isEqualTo(RespInteger.ONE);
        RespValue ttlResp = execute("TTL", "item");
        assertThat(ttlResp).isInstanceOf(RespInteger.class);
        assertThat(((RespInteger) ttlResp).value()).isBetween(1L, 5L);

        // Expire on missing key returns 0
        assertThat(execute("EXPIRE", "ghost", "10")).isEqualTo(RespInteger.ZERO);

        // Arity errors
        assertThat(execute("EXPIRE", "item")).isInstanceOf(RespError.class);
        assertThat(execute("EXPIRE", "item", "notNum")).isInstanceOf(RespError.class);
        assertThat(execute("TTL")).isInstanceOf(RespError.class);
    }

    @Test
    @DisplayName("CommandRegistry should return unknown command error for unrecognized tokens")
    void testUnknownCommand() {
        RespValue resp = execute("UNRECOGNIZED_CMD", "foo");
        assertThat(resp).isInstanceOf(RespError.class);
        assertThat(((RespError) resp).message()).contains("unknown command 'UNRECOGNIZED_CMD'");
    }
}
