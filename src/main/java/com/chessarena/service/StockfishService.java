package com.chessarena.service;

import com.chessarena.dto.EngineEvalResult;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class StockfishService {

    private static final Logger log = LoggerFactory.getLogger(StockfishService.class);

    @Value("${chess.stockfish.path:engine/stockfish.exe}")
    private String configuredPath;

    private final ChessEngineService chessEngineService;

    private static final int[] LEVEL_SKILL = {0, 2, 5, 9, 13, 17, 20};
    private static final int[] LEVEL_ELO = {0, 800, 1100, 1400, 1700, 2000, 2400};

    private static final int[] PAWN_PST = {
        0,  0,  0,  0,  0,  0,  0,  0,
        5, 10, 10,-20,-20, 10, 10,  5,
        5, -5,-10,  0,  0,-10, -5,  5,
        0,  0,  0, 20, 20,  0,  0,  0,
        5,  5, 10, 25, 25, 10,  5,  5,
       10, 10, 20, 30, 30, 20, 10, 10,
       50, 50, 50, 50, 50, 50, 50, 50,
        0,  0,  0,  0,  0,  0,  0,  0
    };

    private static final int[] KNIGHT_PST = {
       -50,-40,-30,-30,-30,-30,-40,-50,
       -40,-20,  0,  5,  5,  0,-20,-40,
       -30,  5, 10, 15, 15, 10,  5,-30,
       -30,  0, 15, 20, 20, 15,  0,-30,
       -30,  5, 15, 20, 20, 15,  5,-30,
       -30,  0, 10, 15, 15, 10,  0,-30,
       -40,-20,  0,  0,  0,  0,-20,-40,
       -50,-40,-30,-30,-30,-30,-40,-50
    };

    private static final int[] BISHOP_PST = {
       -20,-10,-10,-10,-10,-10,-10,-20,
       -10,  5,  0,  0,  0,  0,  5,-10,
       -10, 10, 10, 10, 10, 10, 10,-10,
       -10,  0, 10, 10, 10, 10,  0,-10,
       -10,  5,  5, 10, 10,  5,  5,-10,
       -10,  0,  5, 10, 10,  5,  0,-10,
       -10,  0,  0,  0,  0,  0,  0,-10,
       -20,-10,-10,-10,-10,-10,-10,-20
    };

    private static final int[] CENTER_KING_PST = {
        20, 30, 10,  0,  0, 10, 30, 20,
        20, 20,  0,  0,  0,  0, 20, 20,
       -10,-20,-20,-20,-20,-20,-20,-10,
       -20,-30,-30,-40,-40,-30,-30,-20,
       -30,-40,-40,-50,-50,-40,-40,-30,
       -30,-40,-40,-50,-50,-40,-40,-30,
       -30,-40,-40,-50,-50,-40,-40,-30,
       -30,-40,-40,-50,-50,-40,-40,-30
    };

    public StockfishService(ChessEngineService chessEngineService) {
        this.chessEngineService = chessEngineService;
    }

    public int clampLevel(int level) {
        return Math.max(1, Math.min(6, level));
    }

    public int getEstimatedElo(int level) {
        return LEVEL_ELO[clampLevel(level)];
    }

    public boolean isExternalStockfishAvailable() {
        return resolveStockfishExecutable() != null;
    }

    public EngineEvalResult chooseMoveAndEvaluate(String fen, int level) {
        int lvl = clampLevel(level);
        String executable = resolveStockfishExecutable();
        if (executable != null) {
            try {
                EngineEvalResult uciResult = queryExternalStockfish(executable, fen, lvl, 280);
                if (uciResult != null && uciResult.bestMoveUci() != null) {
                    return uciResult;
                }
            } catch (Exception ex) {
                log.warn("External Stockfish invocation failed, using built-in engine: {}", ex.getMessage());
            }
        }
        return evaluateWithBuiltInEngine(fen, lvl);
    }

    public EngineEvalResult evaluatePosition(String fen) {
        String executable = resolveStockfishExecutable();
        if (executable != null) {
            try {
                EngineEvalResult uciResult = queryExternalStockfish(executable, fen, 6, 150);
                if (uciResult != null) {
                    return uciResult;
                }
            } catch (Exception ex) {
                log.debug("External Stockfish eval fallback: {}", ex.getMessage());
            }
        }
        return evaluateWithBuiltInEngine(fen, 5);
    }

    private String resolveStockfishExecutable() {
        List<String> candidates = List.of(
                configuredPath,
                "engine/stockfish.exe",
                "engine/stockfish",
                "stockfish.exe",
                "stockfish",
                "/usr/games/stockfish",
                "/usr/local/bin/stockfish"
        );
        for (String candidate : candidates) {
            if (candidate == null || candidate.isBlank()) continue;
            File f = new File(candidate);
            if (f.exists() && f.isFile() && f.canExecute()) {
                return f.getAbsolutePath();
            }
        }
        return null;
    }

    private EngineEvalResult queryExternalStockfish(String executable, String fen, int level, int moveTimeMs) throws Exception {
        Process process = new ProcessBuilder(executable)
                .redirectErrorStream(true)
                .start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
             OutputStreamWriter writer = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8)) {

            send(writer, "uci");
            waitForToken(reader, "uciok");

            int skill = LEVEL_SKILL[level];
            send(writer, "setoption name Skill Level value " + skill);
            if (level < 6) {
                send(writer, "setoption name UCI_LimitStrength value true");
                send(writer, "setoption name UCI_Elo value " + LEVEL_ELO[level]);
            } else {
                send(writer, "setoption name UCI_LimitStrength value false");
            }
            send(writer, "isready");
            waitForToken(reader, "readyok");
            send(writer, "position fen " + fen);
            send(writer, "go movetime " + moveTimeMs);

            Board board = new Board();
            board.loadFromFen(fen);
            boolean whiteToMove = board.getSideToMove() == Side.WHITE;

            int lastCp = 0;
            Integer lastMate = null;
            String bestMove = null;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains(" score cp ")) {
                    int idx = line.indexOf(" score cp ") + 10;
                    String rest = line.substring(idx).trim().split("\\s+")[0];
                    int rawCp = Integer.parseInt(rest);
                    lastCp = whiteToMove ? rawCp : -rawCp;
                    lastMate = null;
                } else if (line.contains(" score mate ")) {
                    int idx = line.indexOf(" score mate ") + 12;
                    String rest = line.substring(idx).trim().split("\\s+")[0];
                    int rawMate = Integer.parseInt(rest);
                    lastMate = whiteToMove ? rawMate : -rawMate;
                    lastCp = (lastMate > 0 ? 9000 : -9000);
                }
                if (line.startsWith("bestmove")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2 && !"(none)".equals(parts[1])) {
                        bestMove = parts[1];
                    }
                    break;
                }
            }
            send(writer, "quit");
            return new EngineEvalResult(bestMove, lastCp, lastMate, "Stockfish UCI (Level " + level + ")");
        } finally {
            process.destroyForcibly();
        }
    }

    private void send(OutputStreamWriter writer, String cmd) throws Exception {
        writer.write(cmd + "\n");
        writer.flush();
    }

    private void waitForToken(BufferedReader reader, String token) throws Exception {
        String line;
        int guard = 0;
        while ((line = reader.readLine()) != null && guard++ < 200) {
            if (line.contains(token)) return;
        }
    }

    // =========================================================================
    // Pure-Java 6-Level Alpha-Beta Fallback Engine (Zero External Dependencies)
    // =========================================================================

    EngineEvalResult evaluateWithBuiltInEngine(String fen, int level) {
        Board board = new Board();
        board.loadFromFen(fen);
        List<Move> legal = board.legalMoves();
        if (legal.isEmpty()) {
            int terminalEval = 0;
            Integer mate = null;
            if (board.isMated()) {
                terminalEval = (board.getSideToMove() == Side.WHITE) ? -9500 : 9500;
                mate = (board.getSideToMove() == Side.WHITE) ? -1 : 1;
            }
            return new EngineEvalResult(null, terminalEval, mate, "Built-in StockfishSim L" + level);
        }

        // Level 1: mostly beginner moves with occasional capture recognition
        if (level == 1) {
            List<Move> ordered = orderMoves(board, legal);
            int pool = Math.min(ordered.size(), 6);
            Move chosen = ordered.get(ThreadLocalRandom.current().nextInt(pool));
            int eval = evaluateStaticWhitePerspective(board);
            return new EngineEvalResult(chessEngineService.toUci(chosen), eval, null, "Built-in StockfishSim L1");
        }

        int depth = switch (level) {
            case 2 -> 1;
            case 3 -> 2;
            case 4 -> 2;
            case 5 -> 3;
            default -> 3;
        };

        boolean maximizing = (board.getSideToMove() == Side.WHITE);
        List<Move> ordered = orderMoves(board, legal);
        List<ScoredMove> scored = new ArrayList<>(ordered.size());

        for (Move m : ordered) {
            board.doMove(m);
            int score = alphaBeta(board, depth - 1, -100_000, 100_000, !maximizing);
            board.undoMove();
            scored.add(new ScoredMove(m, score));
        }

        scored.sort((a, b) -> maximizing
                ? Integer.compare(b.score(), a.score())
                : Integer.compare(a.score(), b.score()));

        // Levels 2-4 introduce controlled human-like variance among top moves
        int pickIdx = 0;
        if (level == 2 && scored.size() > 3) {
            pickIdx = ThreadLocalRandom.current().nextInt(Math.min(4, scored.size()));
        } else if (level == 3 && scored.size() > 2 && ThreadLocalRandom.current().nextInt(100) < 35) {
            pickIdx = ThreadLocalRandom.current().nextInt(Math.min(3, scored.size()));
        } else if (level == 4 && scored.size() > 1 && ThreadLocalRandom.current().nextInt(100) < 15) {
            pickIdx = 1;
        }

        ScoredMove best = scored.get(0);
        ScoredMove chosen = scored.get(pickIdx);
        Integer mateIn = Math.abs(best.score()) > 8500 ? (best.score() > 0 ? 1 : -1) : null;
        return new EngineEvalResult(
                chessEngineService.toUci(chosen.move()),
                best.score(),
                mateIn,
                "Built-in StockfishSim L" + level
        );
    }

    private int alphaBeta(Board board, int depth, int alpha, int beta, boolean maximizing) {
        if (board.isMated()) {
            return (board.getSideToMove() == Side.WHITE) ? (-9000 - depth * 10) : (9000 + depth * 10);
        }
        if (board.isDraw() || board.isStaleMate() || board.isInsufficientMaterial()) {
            return 0;
        }
        if (depth <= 0) {
            return evaluateStaticWhitePerspective(board);
        }

        List<Move> moves = orderMoves(board, board.legalMoves());
        if (maximizing) {
            int maxEval = -100_000;
            for (Move m : moves) {
                board.doMove(m);
                int eval = alphaBeta(board, depth - 1, alpha, beta, false);
                board.undoMove();
                if (eval > maxEval) maxEval = eval;
                if (eval > alpha) alpha = eval;
                if (beta <= alpha) break;
            }
            return maxEval;
        } else {
            int minEval = 100_000;
            for (Move m : moves) {
                board.doMove(m);
                int eval = alphaBeta(board, depth - 1, alpha, beta, true);
                board.undoMove();
                if (eval < minEval) minEval = eval;
                if (eval < beta) beta = eval;
                if (beta <= alpha) break;
            }
            return minEval;
        }
    }

    private List<Move> orderMoves(Board board, List<Move> legal) {
        List<Move> sorted = new ArrayList<>(legal);
        sorted.sort((a, b) -> Integer.compare(moveHeuristic(board, b), moveHeuristic(board, a)));
        return sorted;
    }

    private int moveHeuristic(Board board, Move move) {
        int score = 0;
        Piece captured = board.getPiece(move.getTo());
        if (captured != Piece.NONE) {
            Piece attacker = board.getPiece(move.getFrom());
            score += 10 * pieceValue(captured.getPieceType()) - pieceValue(attacker.getPieceType());
        }
        if (move.getPromotion() != null && move.getPromotion() != Piece.NONE) {
            score += 800;
        }
        int rank = move.getTo().getRank().ordinal();
        int file = move.getTo().getFile().ordinal();
        if (rank >= 2 && rank <= 5 && file >= 2 && file <= 5) {
            score += 15;
        }
        return score;
    }

    private int evaluateStaticWhitePerspective(Board board) {
        int score = 0;
        for (Square sq : Square.values()) {
            if (sq == Square.NONE) continue;
            Piece p = board.getPiece(sq);
            if (p == Piece.NONE) continue;

            int val = pieceValue(p.getPieceType());
            int pstIdx = (p.getPieceSide() == Side.WHITE)
                    ? sq.ordinal()
                    : ((7 - sq.getRank().ordinal()) * 8 + sq.getFile().ordinal());

            int pst = switch (p.getPieceType()) {
                case PAWN -> PAWN_PST[pstIdx];
                case KNIGHT -> KNIGHT_PST[pstIdx];
                case BISHOP -> BISHOP_PST[pstIdx];
                case KING -> CENTER_KING_PST[pstIdx];
                default -> 0;
            };

            if (p.getPieceSide() == Side.WHITE) {
                score += val + pst;
            } else {
                score -= (val + pst);
            }
        }
        if (board.isKingAttacked()) {
            score += (board.getSideToMove() == Side.WHITE) ? -35 : 35;
        }
        return score;
    }

    private int pieceValue(PieceType type) {
        if (type == null) return 0;
        return switch (type) {
            case PAWN -> 100;
            case KNIGHT -> 320;
            case BISHOP -> 330;
            case ROOK -> 500;
            case QUEEN -> 900;
            case KING -> 20000;
            default -> 0;
        };
    }

    private record ScoredMove(Move move, int score) {}
}
