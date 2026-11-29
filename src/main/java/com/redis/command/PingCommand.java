package com.redis.command;

import com.redis.protocol.RespBulkString;
import com.redis.protocol.RespError;
import com.redis.protocol.RespSimpleString;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.util.List;

/**
 * PING [message]
 */
public class PingCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.isEmpty()) {
            return RespSimpleString.PONG;
        } else if (args.size() == 1) {
            return new RespBulkString(args.get(0));
        } else {
            return RespError.err("wrong number of arguments for 'ping' command");
        }
    }
}
