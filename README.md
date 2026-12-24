# ChatFlow

Real-time chat platform with WebSocket messaging, JWT auth, chat rooms, direct messages, and online presence.

**Status:** Day 0 — repository bootstrap.

## Tech Stack

| Layer     | Technology                                |
|-----------|-------------------------------------------|
| Backend   | Java 17, Spring Boot 3.3.x, Maven         |
| Realtime  | Spring WebSocket (STOMP)                  |
| Security  | Spring Security + JWT (jjwt)              |
| Data      | PostgreSQL 16, Redis                      |
| Frontend  | React (Vite)                              |
| Infra     | Docker, Docker Compose                    |
| Deploy    | Render (backend), Vercel (frontend)       |

## Features

- User registration + login (BCrypt + JWT)
- Public chat rooms (create, list, join)
- Real-time messaging via WebSocket/STOMP
- Message persistence + paginated history
- Online users per room (Redis)
- Direct messages (1-to-1)
- Typing indicators
- User profiles (display name, avatar URL)
- Swagger API docs at `/swagger-ui.html`

## Local Setup

_Instructions added in later stages._

## Live Demo

_Links added by end of Day 5._
