# ChatFlow

![CI](https://github.com/ankit12p/chatflow/actions/workflows/ci.yml/badge.svg)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Java](https://img.shields.io/badge/Java-17%2B-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen)
![React](https://img.shields.io/badge/React-18-61dafb)

Full-stack real-time chat platform featuring WebSocket/STOMP messaging, stateless JWT auth, public & private rooms with owner management, Redis-backed online presence, friends-gated direct messages, user search, mutual-friend suggestions, and profile customization.

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 17 (compiles with `--release 17`), Spring Boot 3.3.5, Maven |
| Realtime | Spring WebSocket (STOMP over WebSocket) |
| Security | Spring Security + JWT (`jjwt 0.12.6`), BCrypt |
| Data | PostgreSQL 16, Redis 7 |
| Frontend | React 18 (Vite 5), React Router 6, `@stomp/stompjs` 7 |
| Testing | JUnit 5, Mockito, Spring Boot Test, H2 (`@DataJpaTest`) |
| CI & Infra | GitHub Actions, Docker, Docker Compose |

## Key Features

- **Auth & Profiles:** Register/login with BCrypt + JWT, constant-time dummy hash check to prevent user enumeration, and `PATCH /api/auth/me` for display name and avatar updates.
- **Rooms & Access Control:** Create, list, join, leave, and cascade-delete public or private rooms, with owner-only member management (`MembersModal`).
- **Real-Time Messaging:** STOMP pub/sub room chat, paginated message history (`sentAt DESC, id DESC`), and throttled typing indicators.
- **Presence:** Redis multi-session tracking per user per room so closing one tab does not mark a multi-tab user offline.
- **Social Graph & DMs:** Case-insensitive user search (with recent-user fallback), canonical bidirectional friendships (`user_a < user_b`), mutual-friend suggestions, friends-gated 1-to-1 DMs, unread counters, and toast notifications.
- **UI & API Docs:** Responsive UI with preset/uploaded avatars, relative timestamps, Swagger UI at `/swagger-ui.html`, and Actuator health check at `/actuator/health`.

## Architecture

See [ARCHITECTURE.md](./ARCHITECTURE.md) for system overview and key engineering decisions (STOMP auth interceptor, Redis presence key layout, canonical friendship pairs, and N+1 batch query optimization).

## Core API Endpoints

| Area | Endpoints |
|---|---|
| Auth & Profile | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `PATCH /api/auth/me` |
| Rooms | `POST /api/rooms`, `GET /api/rooms`, `GET /api/rooms/mine`, `GET /api/rooms/{id}`, `POST /api/rooms/{id}/join`, `DELETE /api/rooms/{id}` |
| Room Members & Presence | `GET /api/rooms/{id}/members`, `POST /api/rooms/{id}/members/{userId}`, `DELETE /api/rooms/{id}/members/{userId}`, `DELETE /api/rooms/{id}/members/me`, `GET /api/rooms/{id}/online` |
| Messages & DMs | `GET /api/rooms/{roomId}/messages`, `GET /api/dm/conversations`, `GET /api/dm/{username}/messages` |
| Users & Friends | `GET /api/users/search`, `GET /api/friends`, `POST /api/friends/{userId}`, `DELETE /api/friends/{userId}`, `GET /api/friends/suggestions` |
| WebSocket (STOMP) | Endpoint `/ws` · App destinations `/app/rooms/{roomId}/send`, `/app/rooms/{roomId}/typing`, `/app/dm/{username}/send` · Subscriptions `/topic/room.{roomId}`, `/topic/room.{roomId}.typing`, `/user/queue/dm` |

## Local Setup

1. **Start PostgreSQL and Redis:**
   ```powershell
   docker compose up -d
Run the Spring Boot backend (http://localhost:8080):

PowerShell
.\mvnw.cmd spring-boot:run
Run the React frontend (http://localhost:5173):

PowerShell
cd frontend
npm install
npm run dev
Testing & Build
PowerShell
# Run full backend test suite (141 tests)
.\mvnw.cmd test

# Build frontend production bundle
cd frontend
npm run build
License
Licensed under the MIT License.