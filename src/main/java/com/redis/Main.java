package com.redis;

import com.redis.server.RedisServer;

import java.io.IOException;

public class Main {
    public static final int DEFAULT_PORT = 6379;

    public static void main(String[] args) {
        int port = parsePort(args);
        RedisServer server = new RedisServer(port);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Shutting down Java Redis Server...");
            server.stop();
        }, "shutdown-hook"));

        try {
            server.start();
        } catch (IOException e) {
            System.err.println("Fatal: Could not start Redis server on port " + port + ": " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Parses the port from command-line arguments.
     * Supports formats:
     *   --port <port>
     *   -p <port>
     * Defaults to 6379 if not specified.
     *
     * @param args command-line arguments
     * @return port number between 1 and 65535
     * @throws IllegalArgumentException if the port is invalid or missing value
     */
    public static int parsePort(String[] args) {
        int port = DEFAULT_PORT;
        if (args == null || args.length == 0) {
            return port;
        }

        for (int i = 0; i < args.length; i++) {
            if ("--port".equals(args[i]) || "-p".equals(args[i])) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("Missing value for port argument: " + args[i]);
                }
                try {
                    port = Integer.parseInt(args[i + 1]);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Invalid port number: " + args[i + 1], e);
                }
                i++; // Skip the value index
            }
        }

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535, got: " + port);
        }

        return port;
    }
}
