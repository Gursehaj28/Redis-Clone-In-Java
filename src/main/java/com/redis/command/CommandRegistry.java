package com.redis.command;

import com.redis.protocol.RespArray;
import com.redis.protocol.RespBulkString;
import com.redis.protocol.RespError;
import com.redis.protocol.RespInteger;
import com.redis.protocol.RespSimpleString;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry and dispatcher for Redis commands.
 */
public class CommandRegistry {
    private final Map<String, Command> commands = new HashMap<>();

    public CommandRegistry() {
        registerDefaultCommands();
    }

    public void register(String name, Command command) {
        commands.put(name.toUpperCase(Locale.ROOT), command);
    }

    public Command get(String name) {
        if (name == null) {
            return null;
        }
        return commands.get(name.toUpperCase(Locale.ROOT));
    }

    private void registerDefaultCommands() {
        register("PING", new PingCommand());
        register("SET", new SetCommand());
        register("GET", new GetCommand());
        register("DEL", new DelCommand());
        register("EXISTS", new ExistsCommand());
        register("EXPIRE", new ExpireCommand());
        register("TTL", new TtlCommand());
    }

    /**
     * Executes a parsed RESP command array against the given storage engine.
     *
     * @param request the command represented as a RespArray
     * @param store   the in-memory storage engine
     * @return the serialized RESP response value
     */
    public RespValue execute(RespArray request, RedisStore store) {
        if (request == null || request.isNull() || request.size() == 0) {
            return RespError.err("empty command");
        }

        RespValue firstElement = request.get(0);
        String commandName = extractCommandName(firstElement);
        if (commandName == null || commandName.trim().isEmpty()) {
            return RespError.err("empty command name");
        }

        Command command = get(commandName);
        if (command == null) {
            return RespError.err("unknown command '" + commandName + "'");
        }

        List<byte[]> args = new ArrayList<>(request.size() - 1);
        for (int i = 1; i < request.size(); i++) {
            RespValue elem = request.get(i);
            args.add(extractBytes(elem));
        }

        try {
            return command.execute(args, store);
        } catch (Exception e) {
            return RespError.err("ERR execution error: " + e.getMessage());
        }
    }

    private String extractCommandName(RespValue element) {
        if (element instanceof RespBulkString bulk) {
            return bulk.asUtf8String();
        } else if (element instanceof RespSimpleString str) {
            return str.value();
        }
        return null;
    }

    private byte[] extractBytes(RespValue element) {
        if (element instanceof RespBulkString bulk) {
            return bulk.data() != null ? bulk.data() : new byte[0];
        } else if (element instanceof RespSimpleString str) {
            return str.value().getBytes(StandardCharsets.UTF_8);
        } else if (element instanceof RespInteger num) {
            return Long.toString(num.value()).getBytes(StandardCharsets.US_ASCII);
        }
        return new byte[0];
    }
}
