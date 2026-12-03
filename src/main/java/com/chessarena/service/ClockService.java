package com.chessarena.service;

import com.chessarena.dto.AnalysisPointDto;
import com.chessarena.dto.GameStateResponse;
import com.chessarena.dto.MoveDto;
import com.chessarena.model.*;
import com.chessarena.repository.ClockStateRepository;
import com.chessarena.repository.MatchRepository;
import com.chessarena.repository.MoveRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ClockService {

    public record LiveClocks(long whiteRemainingMs, long blackRemainingMs) {}

    public record MoveClockOutcome(boolean timedOut, String timedOutSide, long remainingForMoverMs) {}

    private final ClockStateRepository clockStateRepository;
    private final MatchRepository matchRepository;
    private final MoveRepository moveRepository;
    private final ChessEngineService chessEngineService;
    private final EloService eloService;
    private final SimpMessagingTemplate messagingTemplate;

    public ClockService(ClockStateRepository clockStateRepository,
                        MatchRepository matchRepository,
                        MoveRepository moveRepository,
                        ChessEngineService chessEngineService,
                        EloService eloService,
                        SimpMessagingTemplate messagingTemplate) {
        this.clockStateRepository = clockStateRepository;
        this.matchRepository = matchRepository;
        this.moveRepository = moveRepository;
        this.chessEngineService = chessEngineService;
        this.eloService = eloService;
        this.messagingTemplate = messagingTemplate;
    }

    public LiveClocks computeLiveClocks(ClockState clock) {
        if (clock == null) {
            return new LiveClocks(0L, 0L);
        }
        long white = clock.getWhiteTimeMs();
        long black = clock.getBlackTimeMs();
        if (clock.isRunning()) {
            long elapsed = Math.max(0L, System.currentTimeMillis() - clock.getLastTickEpochMs());
            if ("WHITE".equals(clock.getActiveTurn())) {
                white = Math.max(0L, white - elapsed);
            } else {
                black = Math.max(0L, black - elapsed);
            }
        }
        return new LiveClocks(white, black);
    }

    public MoveClockOutcome consumeAndSwitchTurn(ClockState clock, String movingSide) {
        long now = System.currentTimeMillis();
        long elapsed = clock.isRunning() ? Math.max(0L, now - clock.getLastTickEpochMs()) : 0L;

        if ("WHITE".equals(movingSide)) {
            long remaining = clock.getWhiteTimeMs() - elapsed;
            if (remaining <= 0) {
                clock.setWhiteTimeMs(0L);
                clock.setRunning(false);
                clock.setLastTickEpochMs(now);
                clockStateRepository.save(clock);
                return new MoveClockOutcome(true, "WHITE", 0L);
            }
            long updated = remaining + clock.getIncrementMs();
            clock.setWhiteTimeMs(updated);
            clock.setActiveTurn("BLACK");
            clock.setLastTickEpochMs(now);
            clockStateRepository.save(clock);
            return new MoveClockOutcome(false, null, updated);
        } else {
            long remaining = clock.getBlackTimeMs() - elapsed;
            if (remaining <= 0) {
                clock.setBlackTimeMs(0L);
                clock.setRunning(false);
                clock.setLastTickEpochMs(now);
                clockStateRepository.save(clock);
                return new MoveClockOutcome(true, "BLACK", 0L);
            }
            long updated = remaining + clock.getIncrementMs();
            clock.setBlackTimeMs(updated);
            clock.setActiveTurn("WHITE");
            clock.setLastTickEpochMs(now);
            clockStateRepository.save(clock);
            return new MoveClockOutcome(false, null, updated);
        }
    }

    @Scheduled(fixedDelayString = "${chess.clock.sweep-interval-ms:500}")
    @Transactional
    public void sweepExpiredClocks() {
        List<Match> activeMatches = matchRepository.findByStatusOrderByStartedAtDesc(MatchStatus.IN_PROGRESS);
        for (Match match : activeMatches) {
            ClockState clock = clockStateRepository.findByMatch(match).orElse(null);
            if (clock == null || !clock.isRunning()) {
                continue;
            }
            LiveClocks live = computeLiveClocks(clock);
            if (live.whiteRemainingMs() <= 0 || live.blackRemainingMs() <= 0) {
                boolean whiteFlagged = live.whiteRemainingMs() <= 0;
                clock.setWhiteTimeMs(live.whiteRemainingMs());
                clock.setBlackTimeMs(live.blackRemainingMs());
                clock.setRunning(false);
                clock.setLastTickEpochMs(System.currentTimeMillis());
                clockStateRepository.save(clock);

                match.setStatus(MatchStatus.COMPLETED);
                match.setResult(whiteFlagged ? MatchResult.BLACK_WIN : MatchResult.WHITE_WIN);
                match.setTerminationReason(TerminationReason.TIMEOUT);
                match.setEndedAt(Instant.now());

                List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
                match.setPgn(chessEngineService.buildPgn(match, moves));
                matchRepository.save(match);

                eloService.applyMatchResultOnce(match);

                GameStateResponse payload = buildTimeoutBroadcast(match, clock, moves);
                messagingTemplate.convertAndSend("/topic/games/" + match.getId(), payload);
            }
        }
    }

    private GameStateResponse buildTimeoutBroadcast(Match match, ClockState clock, List<Move> moves) {
        String whiteUser = match.getWhitePlayer() != null ? match.getWhitePlayer().getUsername() : "Stockfish";
        String whiteDisp = match.getWhitePlayer() != null
                ? match.getWhitePlayer().getDisplayName()
                : "Stockfish Level " + match.getAiLevel();
        String blackUser = match.getBlackPlayer() != null ? match.getBlackPlayer().getUsername() : "Stockfish";
        String blackDisp = match.getBlackPlayer() != null
                ? match.getBlackPlayer().getDisplayName()
                : "Stockfish Level " + match.getAiLevel();

        Integer wDelta = (match.getWhiteRatingAfter() != null && match.getWhiteRatingBefore() != null)
                ? match.getWhiteRatingAfter() - match.getWhiteRatingBefore() : null;
        Integer bDelta = (match.getBlackRatingAfter() != null && match.getBlackRatingBefore() != null)
                ? match.getBlackRatingAfter() - match.getBlackRatingBefore() : null;

        List<MoveDto> moveDtos = moves.stream()
                .map(m -> new MoveDto(m.getPly(), m.getMoveNumber(), m.getSide(), m.getUci(), m.getSan(), m.getFenAfter(), m.getTimeLeftMs()))
                .toList();

        return new GameStateResponse(
                match.getId(),
                match.getStatus().name(),
                match.getResult().name(),
                match.getTerminationReason().name(),
                match.isRated(),
                match.isAiMatch(),
                match.getAiLevel(),
                match.getTimeControlCode(),
                match.getInitialTimeMs(),
                match.getIncrementMs(),
                whiteUser,
                whiteDisp,
                match.getWhiteRatingAfter() != null ? match.getWhiteRatingAfter() : match.getWhiteRatingBefore(),
                wDelta,
                blackUser,
                blackDisp,
                match.getBlackRatingAfter() != null ? match.getBlackRatingAfter() : match.getBlackRatingBefore(),
                bDelta,
                match.getCurrentFen(),
                clock.getActiveTurn(),
                false,
                match.getDrawOfferBy(),
                clock.getWhiteTimeMs(),
                clock.getBlackTimeMs(),
                System.currentTimeMillis(),
                "SPECTATOR",
                List.of(),
                moveDtos,
                List.<AnalysisPointDto>of(),
                match.getPgn(),
                null
        );
    }
}
