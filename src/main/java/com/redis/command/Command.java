package com.redis.command;

import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.util.List;

/**
 * Command handler interface.
 */
public interface Command {

    /**
     * Executes the command with arguments against the given storage engine.
     *
     * @param args  the argument byte arrays (excluding the command name itself)
     * @param store the in-memory storage engine
     * @return the RESP response value
     */
    RespValue execute(List<byte[]> args, RedisStore store);
}
