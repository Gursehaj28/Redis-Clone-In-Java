package com.redis.command;

import com.redis.protocol.RespBulkString;
import com.redis.protocol.RespError;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * GET key
 */
public class GetCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.size() != 1) {
            return RespError.err("wrong number of arguments for 'get' command");
        }

        String key = new String(args.get(0), StandardCharsets.UTF_8);
        byte[] value = store.get(key);
        if (value == null) {
            return RespBulkString.NULL;
        }
        return new RespBulkString(value);
    }
}
