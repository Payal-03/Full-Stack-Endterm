package com.chessarena.service;

import com.chessarena.dto.AnalysisPointDto;
import com.chessarena.dto.EngineEvalResult;
import com.chessarena.dto.GameStateResponse;
import com.chessarena.dto.MoveDto;
import com.chessarena.model.*;
import com.chessarena.repository.ClockStateRepository;
import com.chessarena.repository.MatchRepository;
import com.chessarena.repository.MoveRepository;
import com.chessarena.repository.PlayerRepository;
import com.github.bhlangonijr.chesslib.Board;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class GameService {

    private final MatchRepository matchRepository;
    private final MoveRepository moveRepository;
    private final ClockStateRepository clockStateRepository;
    private final PlayerRepository playerRepository;
    private final ChessEngineService chessEngineService;
    private final StockfishService stockfishService;
    private final ClockService clockService;
    private final EloService eloService;
    private final AnalysisService analysisService;
    private final SimpMessagingTemplate messagingTemplate;

    private final ConcurrentHashMap<Long, Object> matchLocks = new ConcurrentHashMap<>();

    public GameService(MatchRepository matchRepository,
                       MoveRepository moveRepository,
                       ClockStateRepository clockStateRepository,
                       PlayerRepository playerRepository,
                       ChessEngineService chessEngineService,
                       StockfishService stockfishService,
                       ClockService clockService,
                       EloService eloService,
                       AnalysisService analysisService,
                       SimpMessagingTemplate messagingTemplate) {
        this.matchRepository = matchRepository;
        this.moveRepository = moveRepository;
        this.clockStateRepository = clockStateRepository;
        this.playerRepository = playerRepository;
        this.chessEngineService = chessEngineService;
        this.stockfishService = stockfishService;
        this.clockService = clockService;
        this.eloService = eloService;
        this.analysisService = analysisService;
        this.messagingTemplate = messagingTemplate;
    }

    private Object lockFor(Long matchId) {
        return matchLocks.computeIfAbsent(matchId, id -> new Object());
    }

    @Transactional
    public Match createPvpMatch(Player white, Player black, TimeControl tc) {
        Match match = new Match();
        match.setWhitePlayer(white);
        match.setBlackPlayer(black);
        match.setRated(true);
        match.setAiMatch(false);
        match.setTimeControlCode(tc.getCode());
        match.setInitialTimeMs(tc.getInitialTimeMs());
        match.setIncrementMs(tc.getIncrementMs());
        match.setWhiteRatingBefore(white.getRating());
        match.setBlackRatingBefore(black.getRating());
        match.setStatus(MatchStatus.IN_PROGRESS);
        match.setResult(MatchResult.ONGOING);
        match.setCurrentFen(Match.INITIAL_FEN);
        match = matchRepository.save(match);

        clockStateRepository.save(new ClockState(match, tc.getInitialTimeMs(), tc.getIncrementMs()));
        match.setPgn(chessEngineService.buildPgn(match, List.of()));
        return matchRepository.save(match);
    }

    @Transactional
    public Match createAiPracticeMatch(Player human, int level, String colorPref, TimeControl tc) {
        int clampedLevel = stockfishService.clampLevel(level);
        boolean humanPlaysWhite = switch (colorPref == null ? "WHITE" : colorPref.toUpperCase()) {
            case "BLACK" -> false;
            case "RANDOM" -> ThreadLocalRandom.current().nextBoolean();
            default -> true;
        };

        Match match = new Match();
        if (humanPlaysWhite) {
            match.setWhitePlayer(human);
            match.setWhiteRatingBefore(human.getRating());
            match.setBlackRatingBefore(stockfishService.getEstimatedElo(clampedLevel));
        } else {
            match.setBlackPlayer(human);
            match.setBlackRatingBefore(human.getRating());
            match.setWhiteRatingBefore(stockfishService.getEstimatedElo(clampedLevel));
        }
        match.setRated(false);
        match.setAiMatch(true);
        match.setAiLevel(clampedLevel);
        match.setTimeControlCode(tc.getCode());
        match.setInitialTimeMs(tc.getInitialTimeMs());
        match.setIncrementMs(tc.getIncrementMs());
        match.setStatus(MatchStatus.IN_PROGRESS);
        match.setResult(MatchResult.ONGOING);
        match.setCurrentFen(Match.INITIAL_FEN);
        match = matchRepository.save(match);

        clockStateRepository.save(new ClockState(match, tc.getInitialTimeMs(), tc.getIncrementMs()));
        match.setPgn(chessEngineService.buildPgn(match, List.of()));
        match = matchRepository.save(match);

        if (!humanPlaysWhite) {
            playAiTurnNow(match.getId());
        }
        return matchRepository.findById(match.getId()).orElse(match);
    }

    public GameStateResponse getGameState(Long matchId, String requesterUsername) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
        ClockState clock = clockStateRepository.findByMatch(match)
                .orElse(new ClockState(match, match.getInitialTimeMs(), match.getIncrementMs()));
        List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
        List<AnalysisPointDto> analysis = analysisService.getAnalysis(matchId);
        return toGameStateResponse(match, clock, moves, analysis, requesterUsername, null);
    }

    public String getPgn(Long matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
        List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
        return chessEngineService.buildPgn(match, moves);
    }

    @Transactional
    public GameStateResponse makeHumanMove(Long matchId, String username, String from, String to, String promotion) {
        GameStateResponse response;
        boolean triggerAi = false;

        synchronized (lockFor(matchId)) {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
            if (match.getStatus() != MatchStatus.IN_PROGRESS) {
                throw new IllegalStateException("Match is already finished.");
            }

            ClockState clock = clockStateRepository.findByMatch(match)
                    .orElseThrow(() -> new IllegalStateException("Missing clock state for match " + matchId));

            String activeTurn = clock.getActiveTurn();
            Player expectedPlayer = "WHITE".equals(activeTurn) ? match.getWhitePlayer() : match.getBlackPlayer();
            if (expectedPlayer == null || !expectedPlayer.getUsername().equalsIgnoreCase(username)) {
                throw new IllegalStateException("It is not your turn to move.");
            }

            response = executeValidatedMove(match, clock, activeTurn, from, to, promotion, username);
            triggerAi = match.isAiMatch() && match.getStatus() == MatchStatus.IN_PROGRESS;
        }

        broadcastPublicState(matchId, response);
        if (triggerAi) {
            scheduleAiReply(matchId);
        }
        return response;
    }

    @Async
    public void scheduleAiReply(Long matchId) {
        try {
            Thread.sleep(160);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        playAiTurnNow(matchId);
    }

    @Transactional
    public GameStateResponse playAiTurnNow(Long matchId) {
        GameStateResponse response;
        synchronized (lockFor(matchId)) {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
            if (!match.isAiMatch() || match.getStatus() != MatchStatus.IN_PROGRESS) {
                return getGameState(matchId, null);
            }
            ClockState clock = clockStateRepository.findByMatch(match)
                    .orElseThrow(() -> new IllegalStateException("Missing clock state"));

            String activeTurn = clock.getActiveTurn();
            boolean isAiTurn = ("WHITE".equals(activeTurn) && match.getWhitePlayer() == null)
                    || ("BLACK".equals(activeTurn) && match.getBlackPlayer() == null);
            if (!isAiTurn) {
                return getGameState(matchId, null);
            }

            int level = match.getAiLevel() != null ? match.getAiLevel() : 1;
            EngineEvalResult eval = stockfishService.chooseMoveAndEvaluate(match.getCurrentFen(), level);
            String uci = eval.bestMoveUci();
            if (uci == null || uci.length() < 4) {
                return getGameState(matchId, null);
            }
            String from = uci.substring(0, 2);
            String to = uci.substring(2, 4);
            String promo = uci.length() >= 5 ? uci.substring(4, 5) : null;

            response = executeValidatedMove(match, clock, activeTurn, from, to, promo, null);
        }
        broadcastPublicState(matchId, response);
        return response;
    }

    private GameStateResponse executeValidatedMove(Match match,
                                                   ClockState clock,
                                                   String activeTurn,
                                                   String from,
                                                   String to,
                                                   String promotion,
                                                   String requesterUsername) {
        ClockService.MoveClockOutcome clockOutcome = clockService.consumeAndSwitchTurn(clock, activeTurn);
        List<Move> history = moveRepository.findByMatchOrderByPlyAsc(match);

        if (clockOutcome.timedOut()) {
            match.setStatus(MatchStatus.COMPLETED);
            match.setResult("WHITE".equals(clockOutcome.timedOutSide()) ? MatchResult.BLACK_WIN : MatchResult.WHITE_WIN);
            match.setTerminationReason(TerminationReason.TIMEOUT);
            match.setEndedAt(Instant.now());
            match.setPgn(chessEngineService.buildPgn(match, history));
            matchRepository.save(match);
            eloService.applyMatchResultOnce(match);
            return toGameStateResponse(match, clock, history, analysisService.getAnalysis(match.getId()), requesterUsername, null);
        }

        ChessEngineService.AppliedMoveResult applied = chessEngineService.validateAndApplyMove(history, from, to, promotion);
        int nextPly = history.size() + 1;
        int moveNumber = (history.size() / 2) + 1;

        Move move = moveRepository.save(new Move(
                match,
                nextPly,
                moveNumber,
                activeTurn,
                applied.uci(),
                applied.san(),
                applied.fenAfter(),
                clockOutcome.remainingForMoverMs()
        ));

        List<Move> updatedMoves = moveRepository.findByMatchOrderByPlyAsc(match);
        match.setCurrentFen(applied.fenAfter());
        match.setDrawOfferBy(null);

        if (applied.gameOver()) {
            clock.setRunning(false);
            clockStateRepository.save(clock);
            match.setStatus(MatchStatus.COMPLETED);
            match.setResult(applied.result());
            match.setTerminationReason(applied.terminationReason());
            match.setEndedAt(Instant.now());
            match.setPgn(chessEngineService.buildPgn(match, updatedMoves));
            matchRepository.save(match);
            eloService.applyMatchResultOnce(match);
            analysisService.analyzeMatchAsync(match.getId());
        } else {
            match.setPgn(chessEngineService.buildPgn(match, updatedMoves));
            matchRepository.save(match);
        }

        return toGameStateResponse(match, clock, updatedMoves, analysisService.getAnalysis(match.getId()), requesterUsername, null);
    }

    @Transactional
    public GameStateResponse resign(Long matchId, String username) {
        GameStateResponse response;
        synchronized (lockFor(matchId)) {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
            if (match.getStatus() != MatchStatus.IN_PROGRESS) {
                throw new IllegalStateException("Match already finished.");
            }
            String side = resolvePlayerSide(match, username);
            if ("SPECTATOR".equals(side)) {
                throw new IllegalStateException("Only active players can resign.");
            }
            ClockState clock = clockStateRepository.findByMatch(match).orElseThrow();
            clock.setRunning(false);
            clockStateRepository.save(clock);

            match.setStatus(MatchStatus.COMPLETED);
            match.setResult("WHITE".equals(side) ? MatchResult.BLACK_WIN : MatchResult.WHITE_WIN);
            match.setTerminationReason(TerminationReason.RESIGNATION);
            match.setEndedAt(Instant.now());

            List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
            match.setPgn(chessEngineService.buildPgn(match, moves));
            matchRepository.save(match);
            eloService.applyMatchResultOnce(match);
            analysisService.analyzeMatchAsync(matchId);

            response = toGameStateResponse(match, clock, moves, analysisService.getAnalysis(matchId), username, null);
        }
        broadcastPublicState(matchId, response);
        return response;
    }

    @Transactional
    public GameStateResponse offerDraw(Long matchId, String username) {
        GameStateResponse response;
        synchronized (lockFor(matchId)) {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
            if (match.getStatus() != MatchStatus.IN_PROGRESS || match.isAiMatch()) {
                throw new IllegalStateException("Draw offers only allowed in active human matches.");
            }
            String side = resolvePlayerSide(match, username);
            if ("SPECTATOR".equals(side)) {
                throw new IllegalStateException("Spectators cannot offer draws.");
            }
            match.setDrawOfferBy(side);
            matchRepository.save(match);
            ClockState clock = clockStateRepository.findByMatch(match).orElseThrow();
            List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
            response = toGameStateResponse(match, clock, moves, List.of(), username, null);
        }
        broadcastPublicState(matchId, response);
        return response;
    }

    @Transactional
    public GameStateResponse acceptDraw(Long matchId, String username) {
        GameStateResponse response;
        synchronized (lockFor(matchId)) {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
            if (match.getStatus() != MatchStatus.IN_PROGRESS) {
                throw new IllegalStateException("Match already finished.");
            }
            String side = resolvePlayerSide(match, username);
            if ("SPECTATOR".equals(side) || match.getDrawOfferBy() == null || match.getDrawOfferBy().equals(side)) {
                throw new IllegalStateException("No pending opponent draw offer to accept.");
            }
            ClockState clock = clockStateRepository.findByMatch(match).orElseThrow();
            clock.setRunning(false);
            clockStateRepository.save(clock);

            match.setStatus(MatchStatus.COMPLETED);
            match.setResult(MatchResult.DRAW);
            match.setTerminationReason(TerminationReason.DRAW_AGREEMENT);
            match.setDrawOfferBy(null);
            match.setEndedAt(Instant.now());

            List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
            match.setPgn(chessEngineService.buildPgn(match, moves));
            matchRepository.save(match);
            eloService.applyMatchResultOnce(match);
            analysisService.analyzeMatchAsync(matchId);

            response = toGameStateResponse(match, clock, moves, analysisService.getAnalysis(matchId), username, null);
        }
        broadcastPublicState(matchId, response);
        return response;
    }

    @Transactional
    public GameStateResponse abortByAdmin(Long matchId) {
        GameStateResponse response;
        synchronized (lockFor(matchId)) {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + matchId));
            ClockState clock = clockStateRepository.findByMatch(match).orElse(null);
            if (clock != null) {
                clock.setRunning(false);
                clockStateRepository.save(clock);
            }
            match.setStatus(MatchStatus.ABORTED);
            match.setResult(MatchResult.ABORTED);
            match.setTerminationReason(TerminationReason.ADMIN_ABORT);
            match.setEndedAt(Instant.now());
            matchRepository.save(match);
            List<Move> moves = moveRepository.findByMatchOrderByPlyAsc(match);
            response = toGameStateResponse(match, clock, moves, List.of(), null, null);
        }
        broadcastPublicState(matchId, response);
        return response;
    }

    private void broadcastPublicState(Long matchId, GameStateResponse state) {
        GameStateResponse publicState = new GameStateResponse(
                state.matchId(),
                state.status(),
                state.result(),
                state.terminationReason(),
                state.rated(),
                state.aiMatch(),
                state.aiLevel(),
                state.timeControlCode(),
                state.initialTimeMs(),
                state.incrementMs(),
                state.whiteUsername(),
                state.whiteDisplayName(),
                state.whiteRating(),
                state.whiteRatingDelta(),
                state.blackUsername(),
                state.blackDisplayName(),
                state.blackRating(),
                state.blackRatingDelta(),
                state.fen(),
                state.activeTurn(),
                state.inCheck(),
                state.drawOfferBy(),
                state.whiteTimeRemainingMs(),
                state.blackTimeRemainingMs(),
                state.serverEpochMs(),
                "BROADCAST",
                state.legalMovesUci(),
                state.moves(),
                state.analysis(),
                state.pgn(),
                state.errorMessage()
        );
        messagingTemplate.convertAndSend("/topic/games/" + matchId, publicState);
    }

    public String resolvePlayerSide(Match match, String username) {
        if (username == null) return "SPECTATOR";
        if (match.getWhitePlayer() != null && match.getWhitePlayer().getUsername().equalsIgnoreCase(username)) {
            return "WHITE";
        }
        if (match.getBlackPlayer() != null && match.getBlackPlayer().getUsername().equalsIgnoreCase(username)) {
            return "BLACK";
        }
        return "SPECTATOR";
    }

    private GameStateResponse toGameStateResponse(Match match,
                                                  ClockState clock,
                                                  List<Move> moves,
                                                  List<AnalysisPointDto> analysis,
                                                  String requesterUsername,
                                                  String errorMessage) {
        ClockService.LiveClocks live = clockService.computeLiveClocks(clock);
        Board board = chessEngineService.replayToBoard(moves);
        List<String> legalMoves = match.getStatus() == MatchStatus.IN_PROGRESS
                ? chessEngineService.getLegalMovesUci(board)
                : List.of();

        String whiteUser = match.getWhitePlayer() != null
                ? match.getWhitePlayer().getUsername()
                : "stockfish-l" + match.getAiLevel();
        String whiteDisp = match.getWhitePlayer() != null
                ? match.getWhitePlayer().getDisplayName()
                : "Stockfish AI (Level " + match.getAiLevel() + ")";

        String blackUser = match.getBlackPlayer() != null
                ? match.getBlackPlayer().getUsername()
                : "stockfish-l" + match.getAiLevel();
        String blackDisp = match.getBlackPlayer() != null
                ? match.getBlackPlayer().getDisplayName()
                : "Stockfish AI (Level " + match.getAiLevel() + ")";

        Integer wRating = match.getWhiteRatingAfter() != null ? match.getWhiteRatingAfter() : match.getWhiteRatingBefore();
        Integer bRating = match.getBlackRatingAfter() != null ? match.getBlackRatingAfter() : match.getBlackRatingBefore();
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
                match.getTerminationReason() != null ? match.getTerminationReason().name() : null,
                match.isRated(),
                match.isAiMatch(),
                match.getAiLevel(),
                match.getTimeControlCode(),
                match.getInitialTimeMs(),
                match.getIncrementMs(),
                whiteUser,
                whiteDisp,
                wRating,
                wDelta,
                blackUser,
                blackDisp,
                bRating,
                bDelta,
                match.getCurrentFen(),
                clock != null ? clock.getActiveTurn() : "WHITE",
                board.isKingAttacked(),
                match.getDrawOfferBy(),
                live.whiteRemainingMs(),
                live.blackRemainingMs(),
                System.currentTimeMillis(),
                resolvePlayerSide(match, requesterUsername),
                legalMoves,
                moveDtos,
                analysis,
                match.getPgn(),
                errorMessage
        );
    }

    public List<Match> getLiveMatches() {
        return matchRepository.findByStatusOrderByStartedAtDesc(MatchStatus.IN_PROGRESS);
    }

    public List<Match> getRecentMatches() {
        return matchRepository.findTop20ByOrderByStartedAtDesc();
    }
}
