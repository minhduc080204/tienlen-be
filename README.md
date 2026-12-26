# Tiến Lên Miền Núi: Backend

Server for a real-time multiplayer card game based on **Tiến Lên**, the popular Vietnamese shedding game. The server owns the game state: it deals cards, validates every move, runs turn timers and settles bets.

**Live demo:** https://tienlenmiennui.vercel.app  
**Related repositories:** [Frontend](https://github.com/minhduc080204/tienlen-fe) · [AI model](https://github.com/minhduc080204/tienlen-ai)

## Highlights

- **Real-time multiplayer** for 2 to 4 players over native WebSocket, with ready check, start countdown, 20-second turn timer, automatic action on timeout and in-room chat
- **Server-side rule engine** that validates every combination and beat
- **Three bot levels**
  - *Easy*: heuristic move scoring
  - *Medium*: tracks discarded cards and samples possible opponent hands to estimate the risk of being beaten
  - *Hard*: a PPO reinforcement learning model served by a separate Python service, with automatic fallback to *Medium* when it is unavailable
- **In-game economy** with token bets, ranked pot payouts, match history and a transaction ledger
- **Web3 payments** on the Polygon Amoy testnet: the server checks each MATIC transfer on-chain (status, sender, recipient, amount), requires a wallet signature from the payer, and redeems each transaction only once
- **Shop** for card skins and DiceBear avatars, with asset storage on Cloudflare R2
- **Authentication** with revocable JWT, BCrypt password hashing and Google sign-in
- **Admin API** for users, matches, transactions, card skins, avatars and token packages, protected by role

## Architecture

```mermaid
flowchart LR
    FE[React frontend] -- REST + JWT --> API[Spring Boot]
    FE -- WebSocket --> API
    API --> DB[(MySQL 8)]
    API -- predict --> AI[FastAPI + PyTorch]
    API -- verify transaction --> CHAIN[Polygon Amoy]
    API -- assets --> R2[Cloudflare R2]
    FE -- send MATIC via MetaMask --> CHAIN
```

## Tech stack

Java 17 · Spring Boot 3.5 · Spring Security · Spring WebSocket · Spring Data JPA · MySQL 8 · JJWT · Web3j · AWS SDK for S3 (used with Cloudflare R2) · Maven · Docker Compose

## Game settlement

| Players | Pot split by finishing order |
|---|---|
| 2 | 100 / 0 |
| 3 | 70 / 30 / 0 |
| 4 | 60 / 30 / 10 / 0 |

## Getting started

### Requirements

- JDK 17+
- Docker, for MySQL

### 1. Start the database

```bash
docker compose up -d
```

The credentials in `docker-compose.yml` are for local development only.

### 2. Configure

Create `src/main/resources/application.properties`. It is ignored by Git.

```properties
server.port=8080

spring.datasource.url=jdbc:mysql://localhost:3306/tienlen?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh
spring.datasource.username=tienlen_user
spring.datasource.password=<db-password>
spring.jpa.hibernate.ddl-auto=update

# Base64 encoded, at least 256 bits
jwt.secret=<base64-secret>

# Same OAuth client id as the frontend. Google sign-in is disabled when empty.
google.client-id=<google-oauth-client-id>

bot.external.url=http://127.0.0.1:8000/predict

blockchain.polygon.rpc-url=https://rpc-amoy.polygon.technology
blockchain.nft-contract-address=<contract-address>
blockchain.admin-wallet-address=<receiving-wallet>

r2.endpoint=<r2-s3-endpoint>
r2.access-key=<access-key>
r2.secret-key=<secret-key>
r2.bucket-name=<bucket>
r2.public-url=<public-bucket-url>
```

### 3. Run

```bash
./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8080`.

### 4. Seed data (optional)

After the first start has created the tables, run the scripts in `src/main/resources/`: `token_packages_seed.sql`, `avatar_items_seed.sql` and `nft_items_seed.sql`.

To get admin access, set the `role` of your account to `ADMIN` in the database and sign in again.

CORS allows `http://localhost:5173` and the live demo. Change `SecurityConfig` to add other origins.

## API overview

| Area | Base path | Purpose |
|---|---|---|
| Auth | `/api/auth` | Register, login, Google login, logout |
| User | `/api/user` | Profile, match history, transactions, settings |
| Rooms | `/api/room` | Create, join, quick join |
| Bot games | `/api/room/bot` | Create, start, play a turn |
| Card skins | `/api/nfts` | Catalogue, owned items, payment verification |
| Avatars | `/api/avatars` | Catalogue, buy with tokens or MATIC, select |
| Token top-up | `/api/tokens/deposit` | Packages, payment verification |
| Admin | `/api/admin` | Dashboard statistics and management |

### WebSocket

```text
ws://localhost:8080/ws/room?roomId=<roomId>&token=<jwt>
```

```json
{ "roomId": 1, "action": "ATTACK", "data": ["31", "32"] }
```

Client actions: `CHAT`, `READY`, `UNREADY`, `ATTACK`, `PASS`.  
Server events include `SYNC_DATA`, `START_COUNTDOWN`, `START_GAME`, `NEXT_TURN`, `GAME_FINISHED`, `GAME_MESSAGE` and `KICKED`.

A card id is `rank * 10 + suit`, with rank 3 to 15 (15 is the 2) and suit 1 to 4.

## Project structure

```text
src/main/java/com/tienlen/be
├── config       # Security, WebSocket, Web3j, R2
├── controller   # REST endpoints
├── service      # Game loop, bots, payments, shop, admin
├── websocket    # Game socket handler
├── model        # Cards, rooms, rule validator
├── entity       # JPA entities
├── repository   # Spring Data repositories
├── security     # JWT filter and current-user resolver
├── dto          # Requests, responses, socket payloads
└── handler      # Global exception handling
```

## Current limitations

Rooms and bot games are held in memory, so the server runs as a single instance and games in progress are lost on restart. Payments use a testnet and have no real monetary value.
