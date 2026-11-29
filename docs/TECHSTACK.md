# Tech Stack Specification: Java Redis Clone

## 1. Overview
This document specifies the technical stack, tools, versions, and architectural decisions for building a lightweight, high-performance, in-memory Redis clone from scratch in Java with zero external runtime dependencies.

---

## 2. Core Language & Runtime
- **Language**: Java
- **Language Version**: Java 17 LTS or Java 21 LTS
  - Features utilized: Records/data classes for RESP frames, enhanced switch expressions, modern concurrency APIs (`java.util.concurrent`), NIO/IO standard streams.
- **Java Standard Library Only (Zero Runtime Dependencies)**:
  - All networking, protocol parsing, concurrency, and data structures are implemented using standard `java.*` libraries.

---

## 3. Build Tool & Project Structure
- **Build Tool**: Apache Maven (3.9+)
- **Project Structure**:
  ```text
  redis-clone/
  ├── pom.xml
  ├── docs/
  │   ├── PRD.md
  │   ├── Design.md
  │   └── TECHSTACK.md
  ├── src/
  │   ├── main/
  │   │   └── java/
  │   │       └── com/
  │   │           └── redis/
  │   │               ├── Main.java
  │   │               ├── server/
  │   │               │   ├── RedisServer.java
  │   │               │   └── ClientHandler.java
  │   │               ├── protocol/
  │   │               │   ├── RespValue.java
  │   │               │   ├── RespType.java
  │   │               │   ├── RespParser.java
  │   │               │   └── RespSerializer.java
  │   │               ├── command/
  │   │               │   ├── Command.java
  │   │               │   ├── CommandRegistry.java
  │   │               │   ├── PingCommand.java
  │   │               │   ├── SetCommand.java
  │   │               │   ├── GetCommand.java
  │   │               │   ├── DelCommand.java
  │   │               │   ├── ExistsCommand.java
  │   │               │   ├── ExpireCommand.java
  │   │               │   └── TtlCommand.java
  │   │               └── storage/
  │   │                   ├── RedisStore.java
  │   │                   ├── RedisEntry.java
  │   │                   └── ConcurrentInMemoryStore.java
  │   └── test/
  │       └── java/
  │           └── com/
  │               └── redis/
  │                   ├── protocol/
  │                   │   └── RespParserTest.java
  │                   ├── command/
  │                   │   └── CommandTest.java
  │                   └── storage/
  │                       └── ConcurrentInMemoryStoreTest.java
  ```

---

## 4. Networking Stack
- **Protocol**: Raw TCP/IP over standard sockets.
- **Components**:
  - `java.net.ServerSocket`: Binds to `0.0.0.0:6379` (configurable port) to accept incoming client connections.
  - `java.net.Socket`: Represents individual client connections.
  - `java.io.BufferedInputStream` & `java.io.BufferedOutputStream`: High-performance stream buffering for socket I/O without per-byte syscall overhead.

---

## 5. Concurrency & Threading Model
- **Thread Management**:
  - `java.util.concurrent.ExecutorService`: Multi-threaded worker pool (`Executors.newCachedThreadPool()` or virtual threads on Java 21) handling client socket lifecycles concurrently.
  - `java.util.concurrent.ScheduledExecutorService`: Dedicated single-threaded scheduled executor for active key expiration sweeps.
- **Storage Concurrency**:
  - `java.util.concurrent.ConcurrentHashMap<String, RedisEntry>`: Thread-safe, lock-striped in-memory data store supporting high-throughput concurrent reads and atomic updates.

---

## 6. Testing & Quality Assurance
- **Unit & Integration Testing**:
  - **Framework**: JUnit 5 (`org.junit.jupiter:junit-jupiter:5.10.2`)
  - **Assertions**: AssertJ (`org.assertj:assertj-core:3.25.3`)
- **End-to-End Client Testing**:
  - Official `redis-cli` tool (Redis 6.x / 7.x) for manual verification, automated shell scripts, and protocol compliance testing.
