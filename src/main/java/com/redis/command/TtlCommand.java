package com.redis.command;

import com.redis.protocol.RespError;
import com.redis.protocol.RespInteger;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * TTL key
 */
public class TtlCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.size() != 1) {
            return RespError.err("wrong number of arguments for 'ttl' command");
        }

        String key = new String(args.get(0), StandardCharsets.UTF_8);
        long remainingTtl = store.ttl(key);
        return new RespInteger(remainingTtl);
    }
}
