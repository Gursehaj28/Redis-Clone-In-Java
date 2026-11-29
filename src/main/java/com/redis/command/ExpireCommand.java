package com.redis.command;

import com.redis.protocol.RespError;
import com.redis.protocol.RespInteger;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * EXPIRE key seconds
 */
public class ExpireCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.size() != 2) {
            return RespError.err("wrong number of arguments for 'expire' command");
        }

        String key = new String(args.get(0), StandardCharsets.UTF_8);
        String secondsStr = new String(args.get(1), StandardCharsets.UTF_8);

        long seconds;
        try {
            seconds = Long.parseLong(secondsStr);
        } catch (NumberFormatException e) {
            return RespError.err("value is not an integer or out of range");
        }

        int result = store.expire(key, seconds);
        return new RespInteger(result);
    }
}
