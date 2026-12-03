# Online Chess Arena with AI (PS02)

Full-stack real-time chess platform built with **Spring Boot 3.2.5**, **Spring WebSocket / STOMP**, **chesslib**, **Spring Security**, **Spring Data JPA (H2)**, and **6-Level Stockfish / Built-in AI Engine**.

## Features Implemented
- **Rated Matchmaking (`POST /api/matchmaking`)**: Matches players by Elo rating window and time control (`1+0`, `2+1`, `3+0`, `3+2`, `5+0`, `10+0`, `10+5`) with real-time WebSocket redirect.
- **Server-Authoritative Rules (`chesslib`)**: Validates legal moves, promotions, checkmate, stalemate, insufficient material, threefold repetition, 50-move rule, resignations, and draw offers.
- **Authoritative Clocks & Reconnect**: Server tracks remaining time and increments in `ClockState` with a `@Scheduled` timeout sweeper. Reloading or reconnecting restores full state via `GET /api/games/{id}` and `/topic/games/{id}`.
- **Idempotent Elo Updates**: Rating math runs once per completed rated match (`eloApplied` guard) and records `RatingHistory`.
- **6 Stockfish Practice Levels**: Uses native Stockfish UCI when an executable is present (`chess.stockfish.path` or `engine/stockfish.exe`) and automatically falls back to a built-in 6-tier pure-Java Alpha-Beta engine so AI practice and evaluation work out of the box on any machine.
- **Per-Move Evaluation Chart, Replay, PGN Export & Original SVG Artwork**: Interactive SVG board with 3 original themes, custom vector SVG pieces, Web Audio sound effects, move-by-move replay scrubber, clickable evaluation graph (`POST /api/games/{id}/analyze`), and standard PGN download (`GET /api/games/{id}/pgn`).
- **Roles**: `PLAYER`, `SPECTATOR`, `ADMIN` (`/admin`).

## Demo Accounts (Seeded on Startup)
- **Player 1**: `alice` / `pass123` (Elo 1450)
- **Player 2**: `bob` / `pass123` (Elo 1420)
- **Player 3**: `carol` / `pass123` (Elo 1610)
- **Spectator**: `spectator` / `pass123`
- **Admin**: `admin` / `admin123`

## Running Locally
```bash
mvn spring-boot:run
```
Open `http://localhost:8085` (uses `${PORT:8085}` so it avoids local port 8080 conflicts and works on cloud hosts).

## Demo Checklist
1. Open two browser sessions (e.g., normal + incognito), sign in as `alice` and `bob`, pick `5+0`, and click **Find Rated Match**.
2. Play moves across both clients via WebSocket (`/app/games/{id}/move` -> `/topic/games/{id}`).
3. Refresh one client mid-game to verify authoritative clock and board restoration.
4. Play a timed finish (or `1+0` / resign / checkmate) to show **Elo update** and **Rating History** on `/players/{username}`.
5. Click **Run Analysis** on a finished game to inspect the **Per-Move Evaluation Chart**, scrub through moves, and download **PGN**.
6. Start a **Practice vs Stockfish AI** game at any of the 6 levels.

## 4-Member Conflict-Free GitHub Submission Plan
This repository is cleanly partitioned into 4 disjoint file sets (`Part1` → `Part4`) with **zero overlapping files**, so all 4 group members commit individually without merge conflicts:
1. **Member 1 (`Part1-Setup-Models-Repos.zip`)**: `pom.xml`, `.gitignore`, `application.properties`, `ChessArenaApplication.java`, `model/*`, `dto/*`, `repository/*`.
2. **Member 2 (`Part2-Security-Engine-Clocks.zip`)**: `config/*`, `ChessEngineService`, `StockfishService`, `EloService`, `ClockService`.
3. **Member 3 (`Part3-Services-Controllers.zip`)**: `PlayerService`, `MatchmakingService`, `GameService`, `AnalysisService`, `controller/*`.
4. **Member 4 (`Part4-UI-SVG-Tests-Docs.zip`)**: `static/*`, `templates/*`, `src/test/*`, `README.md`.
