package com.redis.server;

import com.redis.command.CommandRegistry;
import com.redis.storage.ConcurrentInMemoryStore;
import com.redis.storage.RedisStore;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Multi-threaded TCP server for the Redis clone.
 * Binds to a ServerSocket and dispatches accepted clients to a worker thread pool.
 */
public class RedisServer {
    private final int port;
    private final RedisStore store;
    private final CommandRegistry commandRegistry;

    private ServerSocket serverSocket;
    private ExecutorService clientThreadPool;
    private volatile boolean running;
    private Thread serverThread;

    public RedisServer(int port) {
        this(port, new ConcurrentInMemoryStore(), new CommandRegistry());
    }

    public RedisServer(int port, RedisStore store, CommandRegistry commandRegistry) {
        this.port = port;
        this.store = store;
        this.commandRegistry = commandRegistry;
    }

    /**
     * Starts the server synchronously on the current thread (blocks in accept loop).
     */
    public synchronized void start() throws IOException {
        initServer();
        runAcceptLoop();
    }

    /**
     * Starts the server asynchronously on a background thread.
     */
    public synchronized void startAsync() throws IOException {
        initServer();
        serverThread = new Thread(this::runAcceptLoop, "redis-server-acceptor");
        serverThread.start();
    }

    private void initServer() throws IOException {
        if (running) {
            return;
        }
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress("0.0.0.0", port));
        clientThreadPool = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "redis-client-worker");
            thread.setDaemon(true);
            return thread;
        });
        running = true;
        System.out.println("Redis server listening on port " + getPort());
    }

    private void runAcceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                if (running && clientThreadPool != null && !clientThreadPool.isShutdown()) {
                    clientThreadPool.submit(new ClientHandler(clientSocket, store, commandRegistry));
                } else {
                    clientSocket.close();
                }
            } catch (SocketException e) {
                if (!running) {
                    // Normal server shutdown initiated via stop()
                    break;
                }
                System.err.println("Socket exception in accept loop: " + e.getMessage());
            } catch (IOException e) {
                if (running) {
                    System.err.println("I/O error accepting connection: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Stops the server, closes open sockets, and shuts down the client thread pool.
     */
    public synchronized void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
        if (clientThreadPool != null && !clientThreadPool.isShutdown()) {
            clientThreadPool.shutdown();
            try {
                if (!clientThreadPool.awaitTermination(1, TimeUnit.SECONDS)) {
                    clientThreadPool.shutdownNow();
                }
            } catch (InterruptedException ignored) {
                clientThreadPool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        if (serverThread != null) {
            try {
                serverThread.join(2000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        if (store != null) {
            store.close();
        }
    }

    public boolean isRunning() {
        return running && serverSocket != null && !serverSocket.isClosed();
    }

    public int getPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : port;
    }

    public RedisStore getStore() {
        return store;
    }

    public CommandRegistry getCommandRegistry() {
        return commandRegistry;
    }
}
