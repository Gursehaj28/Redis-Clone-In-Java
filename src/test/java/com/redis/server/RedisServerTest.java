package com.redis.server;

import com.redis.protocol.RespBulkString;
import com.redis.protocol.RespParser;
import com.redis.protocol.RespSerializer;
import com.redis.protocol.RespSimpleString;
import com.redis.protocol.RespValue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RedisServerTest {

    private RedisServer server;

    @AfterEach
    void tearDown() {
        if (server != null && server.isRunning()) {
            server.stop();
        }
    }

    @Test
    @DisplayName("Should bind to port and report isRunning = true")
    void testServerStartsAndBinds() throws Exception {
        server = new RedisServer(0);
        server.startAsync();

        assertThat(server.isRunning()).isTrue();
        assertThat(server.getPort()).isGreaterThan(0);

        server.stop();
        assertThat(server.isRunning()).isFalse();
    }

    @Test
    @DisplayName("Should execute multiple RESP commands on a single persistent client connection")
    void testClientCommandsOverTcp() throws Exception {
        server = new RedisServer(0);
        server.startAsync();
        int serverPort = server.getPort();

        try (Socket clientSocket = new Socket("127.0.0.1", serverPort);
             BufferedOutputStream out = new BufferedOutputStream(clientSocket.getOutputStream());
             BufferedInputStream in = new BufferedInputStream(clientSocket.getInputStream())) {

            // 1. PING command
            out.write("*1\r\n$4\r\nPING\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            RespValue pingResp = RespParser.parse(in);
            assertThat(pingResp).isEqualTo(RespSimpleString.PONG);

            // 2. SET key value
            out.write("*3\r\n$3\r\nSET\r\n$5\r\nmykey\r\n$7\r\nmyvalue\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            RespValue setResp = RespParser.parse(in);
            assertThat(setResp).isEqualTo(RespSimpleString.OK);

            // 3. GET key
            out.write("*2\r\n$3\r\nGET\r\n$5\r\nmykey\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            RespValue getResp = RespParser.parse(in);
            assertThat(getResp).isEqualTo(RespBulkString.of("myvalue"));
        }
    }

    @Test
    @DisplayName("Should support inline commands over TCP (e.g. from telnet or netcat)")
    void testInlineCommandOverTcp() throws Exception {
        server = new RedisServer(0);
        server.startAsync();
        int serverPort = server.getPort();

        try (Socket client = new Socket("127.0.0.1", serverPort);
             OutputStream out = client.getOutputStream();
             InputStream in = client.getInputStream()) {

            out.write("PING\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();

            byte[] buf = new byte[7]; // +PONG\r\n is 7 bytes
            int read = in.read(buf);
            assertThat(new String(buf, 0, read, StandardCharsets.UTF_8)).isEqualTo("+PONG\r\n");
        }
    }

    @Test
    @DisplayName("Should handle 50 concurrent client TCP connections executing commands simultaneously")
    void testConcurrentClientsOverTcp() throws Exception {
        server = new RedisServer(0);
        server.startAsync();
        int serverPort = server.getPort();

        int clientCount = 50;
        ExecutorService clientPool = Executors.newFixedThreadPool(clientCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(clientCount);
        AtomicInteger successCounter = new AtomicInteger();

        for (int i = 0; i < clientCount; i++) {
            final int clientId = i;
            clientPool.submit(() -> {
                try {
                    startLatch.await(); // Synchronize all clients to hit the server at once
                    try (Socket socket = new Socket("127.0.0.1", serverPort);
                         BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream());
                         BufferedInputStream in = new BufferedInputStream(socket.getInputStream())) {

                        String key = "client_key_" + clientId;
                        String val = "client_val_" + clientId;

                        // SET
                        String setCmd = "*3\r\n$3\r\nSET\r\n$" + key.length() + "\r\n" + key 
                                + "\r\n$" + val.length() + "\r\n" + val + "\r\n";
                        out.write(setCmd.getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        RespValue setResp = RespParser.parse(in);
                        assertThat(setResp).isEqualTo(RespSimpleString.OK);

                        // GET
                        String getCmd = "*2\r\n$3\r\nGET\r\n$" + key.length() + "\r\n" + key + "\r\n";
                        out.write(getCmd.getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        RespValue getResp = RespParser.parse(in);
                        assertThat(getResp).isEqualTo(RespBulkString.of(val));

                        successCounter.incrementAndGet();
                    }
                } catch (Exception e) {
                    System.err.println("Client " + clientId + " failed: " + e.getMessage());
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Release all client threads simultaneously
        boolean allFinished = finishLatch.await(10, TimeUnit.SECONDS);
        clientPool.shutdown();

        assertThat(allFinished).isTrue();
        assertThat(successCounter.get()).isEqualTo(clientCount);
    }

    @Test
    @DisplayName("Should handle immediate client disconnect without crashing server")
    void testClientImmediateDisconnect() throws Exception {
        server = new RedisServer(0);
        server.startAsync();
        int serverPort = server.getPort();

        // Connect and immediately close socket
        Socket quickSocket = new Socket("127.0.0.1", serverPort);
        quickSocket.close();

        // Server should still be running and accept the next connection
        assertThat(server.isRunning()).isTrue();

        try (Socket client = new Socket("127.0.0.1", serverPort);
             OutputStream out = client.getOutputStream();
             InputStream in = client.getInputStream()) {

            out.write("PING\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();

            byte[] buf = new byte[7];
            int read = in.read(buf);
            assertThat(new String(buf, 0, read, StandardCharsets.UTF_8)).isEqualTo("+PONG\r\n");
        }
    }

    @Test
    @DisplayName("Should stop cleanly and unblock accept loop")
    void testStopCleanly() throws Exception {
        server = new RedisServer(0);
        server.startAsync();
        assertThat(server.isRunning()).isTrue();

        server.stop();
        assertThat(server.isRunning()).isFalse();

        // Idempotent stop
        server.stop();
        assertThat(server.isRunning()).isFalse();
    }
}
