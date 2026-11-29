package com.redis.command;

import com.redis.protocol.RespError;
import com.redis.protocol.RespSimpleString;
import com.redis.protocol.RespValue;
import com.redis.storage.RedisStore;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * SET key value [EX seconds | PX milliseconds]
 */
public class SetCommand implements Command {

    @Override
    public RespValue execute(List<byte[]> args, RedisStore store) {
        if (args.size() < 2) {
            return RespError.err("wrong number of arguments for 'set' command");
        }

        String key = new String(args.get(0), StandardCharsets.UTF_8);
        byte[] value = args.get(1);
        Long ttlMillis = null;

        if (args.size() > 2) {
            if (args.size() != 4) {
                return RespError.err("syntax error");
            }

            String option = new String(args.get(2), StandardCharsets.UTF_8);
            String timeoutStr = new String(args.get(3), StandardCharsets.UTF_8);
            long timeout;
            try {
                timeout = Long.parseLong(timeoutStr);
            } catch (NumberFormatException e) {
                return RespError.err("value is not an integer or out of range");
            }

            if (timeout <= 0) {
                return RespError.err("invalid expire time in 'set' command");
            }

            if (option.equalsIgnoreCase("EX")) {
                ttlMillis = timeout * 1000L;
            } else if (option.equalsIgnoreCase("PX")) {
                ttlMillis = timeout;
            } else {
                return RespError.err("syntax error");
            }
        }

        store.set(key, value, ttlMillis);
        return RespSimpleString.OK;
    }
}
