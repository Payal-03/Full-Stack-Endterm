package com.chessarena.service;

import com.chessarena.dto.*;
import com.chessarena.model.Match;
import com.chessarena.model.Player;
import com.chessarena.model.Role;
import com.chessarena.repository.MatchRepository;
import com.chessarena.repository.PlayerRepository;
import com.chessarena.repository.RatingHistoryRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final RatingHistoryRepository ratingHistoryRepository;
    private final MatchRepository matchRepository;
    private final PasswordEncoder passwordEncoder;

    public PlayerService(PlayerRepository playerRepository,
                         RatingHistoryRepository ratingHistoryRepository,
                         MatchRepository matchRepository,
                         PasswordEncoder passwordEncoder) {
        this.playerRepository = playerRepository;
        this.ratingHistoryRepository = ratingHistoryRepository;
        this.matchRepository = matchRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Player registerPlayer(RegisterRequest req) {
        String username = req.username().trim().toLowerCase();
        String email = req.email().trim().toLowerCase();
        if (playerRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username already taken: " + username);
        }
        if (playerRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered: " + email);
        }
        Role role = "SPECTATOR".equalsIgnoreCase(req.role()) ? Role.SPECTATOR : Role.PLAYER;
        Player player = new Player(
                username,
                email,
                passwordEncoder.encode(req.password()),
                req.displayName().trim(),
                role,
                1200
        );
        return playerRepository.save(player);
    }

    public Player getByUsernameOrThrow(String username) {
        return playerRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Player not found: " + username));
    }

    public PlayerProfileResponse getProfile(String username) {
        Player p = getByUsernameOrThrow(username);
        List<RatingHistoryDto> history = ratingHistoryRepository.findByPlayerOrderByRecordedAtAsc(p)
                .stream()
                .map(r -> new RatingHistoryDto(
                        r.getMatch().getId(),
                        r.getRatingBefore(),
                        r.getRatingAfter(),
                        r.getDelta(),
                        r.getRecordedAt()))
                .toList();

        List<MatchSummaryDto> recent = matchRepository.findRecentByPlayer(p)
                .stream()
                .limit(20)
                .map(this::toSummary)
                .toList();

        return new PlayerProfileResponse(
                p.getUsername(),
                p.getDisplayName(),
                p.getRole().name(),
                p.getRating(),
                p.getGamesPlayed(),
                p.getWins(),
                p.getLosses(),
                p.getDraws(),
                p.getBio(),
                history,
                recent
        );
    }

    public List<Player> getLeaderboard() {
        return playerRepository.findTop20ByRoleOrderByRatingDesc(Role.PLAYER);
    }

    public MatchSummaryDto toSummary(Match m) {
        String white = m.getWhitePlayer() != null ? m.getWhitePlayer().getUsername() : "Stockfish L" + m.getAiLevel();
        String black = m.getBlackPlayer() != null ? m.getBlackPlayer().getUsername() : "Stockfish L" + m.getAiLevel();
        return new MatchSummaryDto(
                m.getId(),
                white,
                black,
                m.isRated(),
                m.isAiMatch(),
                m.getAiLevel(),
                m.getTimeControlCode(),
                m.getStatus().name(),
                m.getResult().name(),
                m.getTerminationReason() != null ? m.getTerminationReason().name() : null,
                m.getStartedAt(),
                m.getEndedAt()
        );
    }
}
