# System Design Document: Java Redis Clone

## 1. High-Level Architecture
The system follows a modular, layered architecture:

```text
┌─────────────────────────────────────────────────────────────┐
│                      Client (redis-cli)                     │
└──────────────────────────────┬──────────────────────────────┘
                               │ TCP (Port 6379)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                        RedisServer                          │
│               (ServerSocket Acceptor Loop)                  │
└──────────────────────────────┬──────────────────────────────┘
                               │ Dispatches accepted Socket
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                   ThreadPool / ClientHandler                │
│    ┌─────────────────────────┴─────────────────────────┐    │
│    │  RespParser (BufferedInputStream -> Command Token)│    │
│    │  CommandRouter (Lookup & Validate Arguments)      │    │
│    │  RespSerializer (Format Result -> OutputStream)   │    │
│    └─────────────────────────┬─────────────────────────┘    │
└──────────────────────────────┼──────────────────────────────┘
                               │ Read / Write
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                ConcurrentInMemoryStore                      │
│        (ConcurrentHashMap<String, RedisEntry>)              │
│    ┌───────────────────────────────────────────────────┐    │
│    │ - Passive Expiration on Lookup                    │    │
│    │ - Active Expiration Background Sweeper Thread     │    │
│    └───────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────────┘
```

---

## 2. Component Design

### 2.1 Server & Network Layer (`server`)
- **`RedisServer`**:
  - Initializes `ServerSocket` on port 6379.
  - Holds reference to shared `RedisStore` and `CommandRegistry`.
  - Runs continuous accept loop: accepts new `Socket` connections and hands them off to an `ExecutorService` (worker thread pool).
  - Handles server shutdown hook to cleanly close open sockets and release thread pools.
- **`ClientHandler`**:
  - Implements `Runnable` for execution in the thread pool.
  - Manages the client connection lifecycle.
  - Wraps socket streams with `BufferedInputStream` and `BufferedOutputStream`.
  - Iteratively reads incoming RESP commands via `RespParser`, executes them via `CommandRegistry`, and writes the RESP-encoded response via `RespSerializer`.
  - Closes socket cleanly upon EOF or connection reset.

### 2.2 Protocol Layer (`protocol`)
- **RESP2 Wire Format**:
  - Simple String: `+<content>\r\n`
  - Error: `-ERR <message>\r\n`
  - Integer: `:<signed 64-bit integer>\r\n`
  - Bulk String: `$<length>\r\n<bytes>\r\n` (or `$-1\r\n` for nil)
  - Array: `*<element_count>\r\n<element 1>...<element N>`
- **`RespValue`**:
  - Record or class hierarchy modeling the RESP primitives:
    - `RespSimpleString(String value)`
    - `RespError(String message)`
    - `RespInteger(long value)`
    - `RespBulkString(byte[] data)` (or `null` for nil)
    - `RespArray(List<RespValue> elements)`
- **`RespParser`**:
  - Byte-oriented streaming parser reading from `InputStream`.
  - Reads line headers terminated by `\r\n`.
  - Parses arrays of bulk strings (the standard command format sent by `redis-cli`).
  - Handles empty requests or malformed payloads gracefully without desynchronizing the stream.
- **`RespSerializer`**:
  - Writes `RespValue` instances into the client `OutputStream` strictly following RESP2 CRLF formatting.

### 2.3 Storage Layer (`storage`)
- **`RedisEntry`**:
  - Encapsulates stored data:
    - `byte[] value` (or String)
    - `long expiryEpochMillis` (`-1` indicates no expiration).
  - Helper method: `boolean isExpired(long currentTimeMillis)`.
- **`RedisStore` Interface & `ConcurrentInMemoryStore`**:
  - Backing store: `ConcurrentHashMap<String, RedisEntry>`.
  - Operations:
    - `set(String key, byte[] value, Long ttlMillis)`
    - `get(String key)`
    - `delete(String key)`
    - `exists(String key)`
    - `setExpiry(String key, long ttlSeconds)`
    - `getTtl(String key)`
- **Expiration Strategy**:
  1. **Passive Expiration**:
     - Any read/write check evaluates `isExpired()`. If true, the key is removed from `ConcurrentHashMap` and treated as nonexistent.
  2. **Active Expiration**:
     - A background `ScheduledExecutorService` runs at fixed intervals (e.g. 100ms).
     - Samples keys with expirations and removes expired entries to prevent memory leaks from inactive keys.

### 2.4 Command Execution Layer (`command`)
- **`Command` Interface**:
  - `RespValue execute(List<byte[]> args, RedisStore store)`
- **`CommandRegistry`**:
  - Maps command names (case-insensitive, e.g. `"PING"`, `"SET"`) to `Command` implementations.
  - If command is unknown: returns `RespError("ERR unknown command '" + name + "'")`.
- **Supported Commands**:
  - `PingCommand`: Validates arity ($\le 2$), returns `+PONG` or bulk string argument.
  - `SetCommand`: Validates arity ($\ge 3$), supports `EX <seconds>`, stores entry, returns `+OK`.
  - `GetCommand`: Validates arity ($== 2$), queries store, returns bulk string or `$-1\r\n`.
  - `DelCommand`: Accepts 1 or more keys, deletes each, returns integer count of deleted keys.
  - `ExistsCommand`: Accepts 1 or more keys, checks existence, returns integer count.
  - `ExpireCommand`: Parses key and seconds, updates expiry timestamp, returns `1` (success) or `0` (not found).
  - `TtlCommand`: Returns remaining seconds, `-1` (persistent), or `-2` (not found/expired).

---

## 3. Data Flow for Command Execution
1. Client sends RESP array over TCP: `*3\r\n$3\r\nSET\r\n$4\r\nname\r\n$4\r\nJohn\r\n`.
2. `ClientHandler` invokes `RespParser.parse(inputStream)`.
3. `RespParser` returns `RespArray` containing `SET`, `name`, `John`.
4. `ClientHandler` extracts command name (`SET`), looks up `SetCommand` in `CommandRegistry`.
5. `SetCommand` parses arguments, calls `store.set("name", "John".getBytes(), null)`.
6. `SetCommand` returns `RespSimpleString("OK")`.
7. `RespSerializer.write(outputStream, response)` writes `+OK\r\n` and flushes.
8. Client receives `+OK`.
