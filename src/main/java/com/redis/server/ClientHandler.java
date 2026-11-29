package com.redis.server;

import com.redis.command.CommandRegistry;
import com.redis.protocol.RespArray;
import com.redis.protocol.RespError;
import com.redis.protocol.RespParser;
import com.redis.protocol.RespSerializer;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.Socket;

/**
 * Handles a persistent client TCP socket connection.
 * Reads RESP frames in a loop, executes commands, and writes RESP responses.
 */
public class ClientHandler implements Runnable {
    private final Socket clientSocket;
    private final RedisStore store;
    private final CommandRegistry commandRegistry;

    public ClientHandler(Socket clientSocket, RedisStore store, CommandRegistry commandRegistry) {
        this.clientSocket = clientSocket;
        this.store = store;
        this.commandRegistry = commandRegistry;
    }

    @Override
    public void run() {
        try (clientSocket;
             BufferedInputStream in = new BufferedInputStream(clientSocket.getInputStream());
             BufferedOutputStream out = new BufferedOutputStream(clientSocket.getOutputStream())) {

            while (!clientSocket.isClosed()) {
                RespValue request = RespParser.parse(in);
                if (request == null) {
                    // Client disconnected cleanly (EOF)
                    break;
                }

                RespValue response;
                if (request instanceof RespArray commandArray) {
                    response = commandRegistry.execute(commandArray, store);
                } else {
                    response = RespError.err("expected command array or inline command");
                }

                RespSerializer.serialize(response, out);
                out.flush();
            }
        } catch (IOException e) {
            // Client closed connection or network reset
        } catch (Exception e) {
            System.err.println("Unexpected error processing client request: " + e.getMessage());
        }
    }
}
