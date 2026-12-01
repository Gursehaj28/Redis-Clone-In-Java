# TR-102 Daily Training Diary — JCacheDB

- **Project:** JCacheDB (Multi-Threaded In-Memory Key-Value Store in Java 21 implementing RESP2 on TCP port `6379`, package `com.redis.*`, zero runtime dependencies)
- **Student:** Gursehaj Singh (CRN: `2415088`, URN: `2434988`, B.Tech CSE, GNDEC Ludhiana)
- **Training Organization:** QuadB Technologies, Ludhiana
- **Mentor:** Mr. Vinayak Kalra
- **Duration:** 29/06/2026 to 28/07/2026 (22 Working Days, Mon–Fri)

| Date | Day | Focus Area | Work Done & Deliverable |
| :--- | :--- | :--- | :--- |
| 29/06/2026 | Monday | Problem Study | Analyzed in-memory store requirements and defined JCacheDB scope. |
| 30/06/2026 | Tuesday | PRD Authoring | Authored Product Requirements Document covering TCP server and core commands. |
| 01/07/2026 | Wednesday | System Design | Drafted modular System Design spec for `com.redis.*` layered architecture. |
| 02/07/2026 | Thursday | Project Setup | Configured Maven project with Java 21, JUnit 5, zero dependencies. |
| 03/07/2026 | Friday | Protocol Analysis | Studied RESP2 wire framing rules for five core data types. |
| 06/07/2026 | Monday | RESP Data Model | Implemented sealed `RespValue` interface and five immutable RESP2 record types. |
| 07/07/2026 | Tuesday | RESP Parser | Built streaming byte-level `RespParser` with `readFully` bulk string parsing. |
| 08/07/2026 | Wednesday | Inline Parsing | Extended `RespParser` to tokenize inline ASCII commands cleanly over TCP. |
| 09/07/2026 | Thursday | RESP Serializer | Implemented `RespSerializer` formatting CRLF-delimited RESP2 frames to output streams. |
| 10/07/2026 | Friday | Protocol Testing | Added 17 unit tests in `RespParserTest` and `RespSerializerTest`. |
| 13/07/2026 | Monday | Storage Engine | Built `ConcurrentInMemoryStore` backed by `ConcurrentHashMap` for thread-safe storage. |
| 14/07/2026 | Tuesday | TTL Expiration | Added passive CAS lazy TTL and 100 ms daemon `ScheduledExecutorService` sweeper. |
| 15/07/2026 | Wednesday | Command Routing | Created `CommandRegistry` with case-insensitive lookup and `PING`, `SET` (`EX`/`PX`). |
| 16/07/2026 | Thursday | Core Commands | Implemented `GET`, `DEL`, `EXISTS`, `EXPIRE`, and `TTL` command handlers. |
| 17/07/2026 | Friday | Engine Testing | Wrote 19 unit tests verifying storage concurrency, expiration, and commands. |
| 20/07/2026 | Monday | TCP Server | Built multi-threaded `RedisServer` using `CachedThreadPool`, `SO_REUSEADDR`, `--port`/`-p` CLI. |
| 21/07/2026 | Tuesday | Client Lifecycle | Implemented `ClientHandler` managing persistent TCP sessions and graceful EOF handling. |
| 22/07/2026 | Wednesday | Burst Testing | Verified 50-client TCP burst and 5,000-op concurrency tests safely. |
| 23/07/2026 | Thursday | Full Test Suite | Verified all 44/44 unit and integration tests passing in 0.626s. |
| 24/07/2026 | Friday | Build Packaging | Configured Maven Shade plugin to package self-contained executable fat JAR. |
| 27/07/2026 | Monday | End-to-End Check | Verified live server protocol compliance using `redis-cli` and added Javadocs. |
| 28/07/2026 | Tuesday | Final Submission | Finalized TR-102 training report and pushed clean repository to GitHub. |
