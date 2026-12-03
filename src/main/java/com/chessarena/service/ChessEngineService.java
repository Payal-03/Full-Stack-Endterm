package com.chessarena.service;

import com.chessarena.model.Match;
import com.chessarena.model.MatchResult;
import com.chessarena.model.TerminationReason;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveList;
import org.springframework.stereotype.Service;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class ChessEngineService {

    public record AppliedMoveResult(
            String uci,
            String san,
            String fenAfter,
            boolean gameOver,
            MatchResult result,
            TerminationReason terminationReason
    ) {}

    public Board replayToBoard(List<com.chessarena.model.Move> history) {
        Board board = new Board();
        for (com.chessarena.model.Move m : history) {
            Move libMove = parseUciMove(m.getUci(), board.getSideToMove());
            board.doMove(libMove);
        }
        return board;
    }

    public List<String> getLegalMovesUci(Board board) {
        return board.legalMoves().stream()
                .map(this::toUci)
                .toList();
    }

    public AppliedMoveResult validateAndApplyMove(List<com.chessarena.model.Move> history,
                                                  String fromSq,
                                                  String toSq,
                                                  String promotion) {
        Board board = replayToBoard(history);
        String uciInput = normalizeUci(fromSq, toSq, promotion);

        List<Move> legal = board.legalMoves();
        Move matched = null;
        for (Move candidate : legal) {
            String candidateUci = toUci(candidate);
            if (candidateUci.equalsIgnoreCase(uciInput)) {
                matched = candidate;
                break;
            }
            // If promotion omitted on pawn reaching 8th/1st rank, default to queen
            if ((promotion == null || promotion.isBlank())
                    && candidateUci.length() == 5
                    && candidateUci.startsWith(uciInput)
                    && candidateUci.endsWith("q")) {
                matched = candidate;
                break;
            }
        }

        if (matched == null) {
            throw new IllegalArgumentException("Illegal chess move: " + uciInput);
        }

        MoveList moveList = new MoveList();
        for (com.chessarena.model.Move prev : history) {
            moveList.add(parseUciMove(prev.getUci(), moveList.size() % 2 == 0 ? Side.WHITE : Side.BLACK));
        }
        moveList.add(matched);
        String[] sanArray = moveList.toSanArray();
        String san = sanArray[sanArray.length - 1];

        board.doMove(matched);
        String fenAfter = board.getFen();

        MatchResult result = MatchResult.ONGOING;
        TerminationReason termination = null;
        boolean gameOver = false;

        if (board.isMated()) {
            gameOver = true;
            // Side to move is the one checkmated
            result = (board.getSideToMove() == Side.WHITE) ? MatchResult.BLACK_WIN : MatchResult.WHITE_WIN;
            termination = TerminationReason.CHECKMATE;
        } else if (board.isStaleMate()) {
            gameOver = true;
            result = MatchResult.DRAW;
            termination = TerminationReason.STALEMATE;
        } else if (board.isInsufficientMaterial()) {
            gameOver = true;
            result = MatchResult.DRAW;
            termination = TerminationReason.INSUFFICIENT_MATERIAL;
        } else if (board.isRepetition()) {
            gameOver = true;
            result = MatchResult.DRAW;
            termination = TerminationReason.THREEFOLD_REPETITION;
        } else if (board.getHalfMoveCounter() >= 100) {
            gameOver = true;
            result = MatchResult.DRAW;
            termination = TerminationReason.FIFTY_MOVE_RULE;
        }

        return new AppliedMoveResult(toUci(matched), san, fenAfter, gameOver, result, termination);
    }

    public String buildPgn(Match match, List<com.chessarena.model.Move> moves) {
        String date = DateTimeFormatter.ofPattern("yyyy.MM.dd")
                .withZone(ZoneOffset.UTC)
                .format(match.getStartedAt());

        String whiteName = match.getWhitePlayer() != null
                ? match.getWhitePlayer().getUsername()
                : "Stockfish L" + (match.getAiLevel() != null ? match.getAiLevel() : 1);
        String blackName = match.getBlackPlayer() != null
                ? match.getBlackPlayer().getUsername()
                : "Stockfish L" + (match.getAiLevel() != null ? match.getAiLevel() : 1);

        String whiteElo = match.getWhiteRatingBefore() != null ? String.valueOf(match.getWhiteRatingBefore()) : "?";
        String blackElo = match.getBlackRatingBefore() != null ? String.valueOf(match.getBlackRatingBefore()) : "?";

        StringBuilder sb = new StringBuilder();
        sb.append("[Event \"").append(match.isAiMatch() ? "AI Practice Match" : "Rated Arena Match").append("\"]\n");
        sb.append("[Site \"Online Chess Arena\"]\n");
        sb.append("[Date \"").append(date).append("\"]\n");
        sb.append("[Round \"-\"]\n");
        sb.append("[White \"").append(whiteName).append("\"]\n");
        sb.append("[Black \"").append(blackName).append("\"]\n");
        sb.append("[Result \"").append(match.getResult().getPgnResult()).append("\"]\n");
        sb.append("[WhiteElo \"").append(whiteElo).append("\"]\n");
        sb.append("[BlackElo \"").append(blackElo).append("\"]\n");
        sb.append("[TimeControl \"").append(match.getInitialTimeMs() / 1000).append("+")
                .append(match.getIncrementMs() / 1000).append("\"]\n\n");

        for (int i = 0; i < moves.size(); i++) {
            com.chessarena.model.Move m = moves.get(i);
            if ("WHITE".equals(m.getSide())) {
                sb.append(m.getMoveNumber()).append(". ").append(m.getSan()).append(" ");
            } else {
                if (i == 0) {
                    sb.append(m.getMoveNumber()).append("... ");
                }
                sb.append(m.getSan()).append(" ");
            }
        }
        sb.append(match.getResult().getPgnResult()).append("\n");
        return sb.toString();
    }

    public Move parseUciMove(String uci, Side side) {
        String clean = uci.trim().toLowerCase(Locale.ROOT);
        Square from = Square.valueOf(clean.substring(0, 2).toUpperCase(Locale.ROOT));
        Square to = Square.valueOf(clean.substring(2, 4).toUpperCase(Locale.ROOT));
        if (clean.length() >= 5) {
            Piece promo = switch (clean.charAt(4)) {
                case 'q' -> side == Side.WHITE ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN;
                case 'r' -> side == Side.WHITE ? Piece.WHITE_ROOK : Piece.BLACK_ROOK;
                case 'b' -> side == Side.WHITE ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP;
                case 'n' -> side == Side.WHITE ? Piece.WHITE_KNIGHT : Piece.BLACK_KNIGHT;
                default -> Piece.NONE;
            };
            return new Move(from, to, promo);
        }
        return new Move(from, to);
    }

    public String toUci(Move move) {
        String base = move.getFrom().value().toLowerCase(Locale.ROOT)
                + move.getTo().value().toLowerCase(Locale.ROOT);
        if (move.getPromotion() != null && move.getPromotion() != Piece.NONE) {
            char p = switch (move.getPromotion().getPieceType()) {
                case QUEEN -> 'q';
                case ROOK -> 'r';
                case BISHOP -> 'b';
                case KNIGHT -> 'n';
                default -> '\0';
            };
            if (p != '\0') {
                return base + p;
            }
        }
        return base;
    }

    private String normalizeUci(String fromSq, String toSq, String promotion) {
        String f = fromSq == null ? "" : fromSq.trim().toLowerCase(Locale.ROOT);
        String t = toSq == null ? "" : toSq.trim().toLowerCase(Locale.ROOT);
        String p = promotion == null ? "" : promotion.trim().toLowerCase(Locale.ROOT);
        return f + t + p;
    }
}
