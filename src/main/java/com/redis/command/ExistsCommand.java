package com.redis.command;

import com.redis.protocol.RespError;
import com.redis.protocol.RespInteger;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * EXISTS key [key ...]
 */
public class ExistsCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.isEmpty()) {
            return RespError.err("wrong number of arguments for 'exists' command");
        }

        String[] keys = new String[args.size()];
        for (int i = 0; i < args.size(); i++) {
            keys[i] = new String(args.get(i), StandardCharsets.UTF_8);
        }

        int count = store.exists(keys);
        return new RespInteger(count);
    }
}
