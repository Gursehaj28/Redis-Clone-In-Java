# Product Requirement Document (PRD): Java Redis Clone

## 1. Executive Summary
The goal of this project is to build an in-memory, key-value database server in pure Java from scratch. The server communicates over TCP and implements the Redis Serialization Protocol (RESP2), making it directly compatible with official Redis clients such as `redis-cli`.

---

## 2. Goals & Non-Goals

### Goals
- Fully functional TCP server listening on standard port `6379`.
- Clean, robust implementation of the RESP2 wire protocol parser and serializer.
- In-memory key-value storage engine using Java concurrency primitives (`ConcurrentHashMap`).
- Support core Redis commands: `PING`, `SET`, `GET`, `DEL`, `EXISTS`, `EXPIRE`, `TTL`.
- Support key expiration with both passive (lazy) check and active (periodic background sweep) eviction strategies.
- Concurrent client connection handling via multi-threading.
- Verification and end-to-end testing with official `redis-cli`.

### Non-Goals
- Persistence (RDB/AOF persistence is out of scope for MVP).
- Advanced Redis data structures (Hashes, Lists, Sets, Sorted Sets, Streams) — MVP focuses on String key-value pairs.
- Pub/Sub, transactions (`MULTI`/`EXEC`), clustering, and replication.

---

## 3. Functional Requirements

### 3.1 Network & Connection Management
- **FR-1**: Server must bind to `0.0.0.0` on port `6379` (or a port passed as command-line argument).
- **FR-2**: Server must accept multiple concurrent TCP connections without blocking.
- **FR-3**: Server must gracefully handle client disconnects (EOF) without crashing or leaking socket descriptors.

### 3.2 RESP2 Protocol Handling
- **FR-4**: Parse client requests formatted as RESP Arrays of Bulk Strings (`*<count>\r\n$<len>\r\n<data>\r\n...`).
- **FR-5**: Format server responses into standard RESP2 types:
  - Simple String: `+<string>\r\n`
  - Simple Error: `-ERR <message>\r\n`
  - Integer: `:<number>\r\n`
  - Bulk String: `$<length>\r\n<data>\r\n`
  - Null Bulk String: `$-1\r\n`
  - Array: `*<count>\r\n...`

### 3.3 Core Command Specifications
- **FR-6: `PING [message]`**
  - Without arguments: returns Simple String `+PONG\r\n`.
  - With argument: returns Bulk String echoing the argument.
- **FR-7: `SET key value [EX seconds]`**
  - Stores the key and value in the in-memory store.
  - Optional `EX <seconds>` flag sets a time-to-live in seconds.
  - Returns Simple String `+OK\r\n`.
- **FR-8: `GET key`**
  - Returns Bulk String containing the stored value.
  - Returns Null Bulk String `$-1\r\n` if the key does not exist or has expired.
- **FR-9: `DEL key [key ...]`**
  - Deletes one or more specified keys.
  - Returns Integer representing the number of keys successfully removed.
- **FR-10: `EXISTS key [key ...]`**
  - Checks existence of specified keys (expired keys count as non-existent).
  - Returns Integer representing the count of existing keys.
- **FR-11: `EXPIRE key seconds`**
  - Sets a TTL (in seconds) on an existing key.
  - Returns Integer `1` if the timeout was set, `0` if the key does not exist or expired.
- **FR-12: `TTL key`**
  - Returns remaining time-to-live in seconds:
    - Positive integer: remaining TTL in seconds.
    - `-1`: key exists but has no associated expire.
    - `-2`: key does not exist or has expired.

### 3.4 Key Expiration Engine
- **FR-13 (Lazy/Passive Expiration)**: Any key access (`GET`, `EXISTS`, `TTL`, `DEL`) checks if current time $\ge$ expiration timestamp. If expired, the key is purged immediately and treated as non-existent.
- **FR-14 (Active/Periodic Expiration)**: A background daemon periodically (e.g., every 100ms) samples keys with expiration deadlines and deletes expired keys to reclaim memory.

---

## 4. Non-Functional Requirements
- **NFR-1 (Performance)**: Sub-millisecond response latency for single-key operations.
- **NFR-2 (Thread Safety)**: Thread-safe data store operations under high concurrent client load without race conditions or deadlocks.
- **NFR-3 (Extensibility)**: Modular architecture allowing additional commands to be registered without modifying core server/parser logic.
- **NFR-4 (Robustness)**: Malformed RESP commands must return an appropriate `-ERR ...` response rather than terminating the client connection.
