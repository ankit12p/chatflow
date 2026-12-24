# ChatFlow Architecture & Key Design Decisions

## System Overview
ChatFlow is a full-stack real-time messaging platform built with a **Spring Boot 3.3.5** backend (REST + WebSocket/STOMP), **PostgreSQL 16** for relational persistence, **Redis 7** for ephemeral room presence, and a **React 18 + Vite** frontend.

## Key Engineering Decisions
- **Stateless JWT Auth + STOMP Channel Security:** REST endpoints use a stateless OncePerRequestFilter (JwtAuthenticationFilter), while WebSocket connections authenticate on the STOMP CONNECT frame (WebSocketAuthChannelInterceptor) and attach a StompPrincipal.
- **Redis Multi-Session Presence:** PresenceService tracks active sessions per user per room in Redis sets (presence:room:{id}:user:{username}:sessions) with a 30-minute TTL so closing one browser tab does not prematurely mark a multi-tab user offline.
- **Canonical Friendship Pairs & DM Gating:** Friendship normalizes (user_a_id, user_b_id) with user_a < user_b and enforces uk_friendship_pair, preventing duplicate symmetric rows and gating 1-to-1 DMs in DirectMessageService.send.
- **Query & Pagination Hygiene:** Message and DM histories use paginated queries with deterministic tie-breakers (sentAt DESC, id DESC) and @EntityGraph to avoid lazy-loading pitfalls, while room listings batch-fetch member counts (countByRoomIds) to avoid N+1 queries.
- **Global Exception Mapping:** GlobalExceptionHandler maps domain and validation exceptions cleanly to HTTP status codes (400, 401, 403, 404, 409).