package com.redis.command;

import com.redis.protocol.RespError;
import com.redis.protocol.RespInteger;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * DEL key [key ...]
 */
public class DelCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.isEmpty()) {
            return RespError.err("wrong number of arguments for 'del' command");
        }

        String[] keys = new String[args.size()];
        for (int i = 0; i < args.size(); i++) {
            keys[i] = new String(args.get(i), StandardCharsets.UTF_8);
        }

        int count = store.del(keys);
        return new RespInteger(count);
    }
}
