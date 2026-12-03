package com.chessarena.service;

import com.chessarena.model.*;
import com.chessarena.repository.MatchRepository;
import com.chessarena.repository.PlayerRepository;
import com.chessarena.repository.RatingHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EloService {

    private final PlayerRepository playerRepository;
    private final MatchRepository matchRepository;
    private final RatingHistoryRepository ratingHistoryRepository;

    public EloService(PlayerRepository playerRepository,
                      MatchRepository matchRepository,
                      RatingHistoryRepository ratingHistoryRepository) {
        this.playerRepository = playerRepository;
        this.matchRepository = matchRepository;
        this.ratingHistoryRepository = ratingHistoryRepository;
    }

    /**
     * Applies Elo rating updates atomically and idempotently (at most once per match).
     */
    @Transactional
    public synchronized void applyMatchResultOnce(Match match) {
        if (match == null || match.getId() == null) {
            return;
        }
        Match managed = matchRepository.findById(match.getId()).orElse(match);
        if (managed.isEloApplied()) {
            return;
        }
        if (managed.getResult() == MatchResult.ONGOING || managed.getResult() == MatchResult.ABORTED) {
            return;
        }

        Player white = managed.getWhitePlayer();
        Player black = managed.getBlackPlayer();

        // Update W/D/L counts for human participants even in unrated games,
        // and apply Elo math only when rated PvP with two distinct players.
        if (!managed.isRated() || managed.isAiMatch() || white == null || black == null
                || white.getId().equals(black.getId())) {
            updateNonRatedStats(managed, white, black);
            managed.setEloApplied(true);
            matchRepository.save(managed);
            return;
        }

        int whiteBefore = white.getRating();
        int blackBefore = black.getRating();

        double scoreWhite = switch (managed.getResult()) {
            case WHITE_WIN -> 1.0;
            case BLACK_WIN -> 0.0;
            case DRAW -> 0.5;
            default -> 0.5;
        };
        double scoreBlack = 1.0 - scoreWhite;

        double expectedWhite = expectedScore(whiteBefore, blackBefore);
        double expectedBlack = expectedScore(blackBefore, whiteBefore);

        int kWhite = kFactor(white);
        int kBlack = kFactor(black);

        int whiteAfter = Math.max(100, (int) Math.round(whiteBefore + kWhite * (scoreWhite - expectedWhite)));
        int blackAfter = Math.max(100, (int) Math.round(blackBefore + kBlack * (scoreBlack - expectedBlack)));

        white.setRating(whiteAfter);
        white.setGamesPlayed(white.getGamesPlayed() + 1);
        black.setRating(blackAfter);
        black.setGamesPlayed(black.getGamesPlayed() + 1);

        if (managed.getResult() == MatchResult.WHITE_WIN) {
            white.setWins(white.getWins() + 1);
            black.setLosses(black.getLosses() + 1);
        } else if (managed.getResult() == MatchResult.BLACK_WIN) {
            black.setWins(black.getWins() + 1);
            white.setLosses(white.getLosses() + 1);
        } else if (managed.getResult() == MatchResult.DRAW) {
            white.setDraws(white.getDraws() + 1);
            black.setDraws(black.getDraws() + 1);
        }

        playerRepository.save(white);
        playerRepository.save(black);

        if (!ratingHistoryRepository.existsByMatchIdAndPlayerId(managed.getId(), white.getId())) {
            ratingHistoryRepository.save(new RatingHistory(white, managed, whiteBefore, whiteAfter));
        }
        if (!ratingHistoryRepository.existsByMatchIdAndPlayerId(managed.getId(), black.getId())) {
            ratingHistoryRepository.save(new RatingHistory(black, managed, blackBefore, blackAfter));
        }

        managed.setWhiteRatingBefore(whiteBefore);
        managed.setBlackRatingBefore(blackBefore);
        managed.setWhiteRatingAfter(whiteAfter);
        managed.setBlackRatingAfter(blackAfter);
        managed.setEloApplied(true);
        matchRepository.save(managed);

        // Keep caller entity synced
        match.setWhiteRatingAfter(whiteAfter);
        match.setBlackRatingAfter(blackAfter);
        match.setEloApplied(true);
    }

    private void updateNonRatedStats(Match match, Player white, Player black) {
        if (white != null) {
            white.setGamesPlayed(white.getGamesPlayed() + 1);
            if (match.getResult() == MatchResult.WHITE_WIN) white.setWins(white.getWins() + 1);
            else if (match.getResult() == MatchResult.BLACK_WIN) white.setLosses(white.getLosses() + 1);
            else if (match.getResult() == MatchResult.DRAW) white.setDraws(white.getDraws() + 1);
            playerRepository.save(white);
        }
        if (black != null) {
            black.setGamesPlayed(black.getGamesPlayed() + 1);
            if (match.getResult() == MatchResult.BLACK_WIN) black.setWins(black.getWins() + 1);
            else if (match.getResult() == MatchResult.WHITE_WIN) black.setLosses(black.getLosses() + 1);
            else if (match.getResult() == MatchResult.DRAW) black.setDraws(black.getDraws() + 1);
            playerRepository.save(black);
        }
    }

    public double expectedScore(int ratingA, int ratingB) {
        return 1.0 / (1.0 + Math.pow(10.0, (ratingB - ratingA) / 400.0));
    }

    private int kFactor(Player player) {
        if (player.getGamesPlayed() < 20) return 32;
        if (player.getRating() >= 2100) return 16;
        return 24;
    }
}
