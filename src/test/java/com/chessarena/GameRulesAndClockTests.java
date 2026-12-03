package com.chessarena;

import com.chessarena.dto.GameStateResponse;
import com.chessarena.model.*;
import com.chessarena.repository.ClockStateRepository;
import com.chessarena.repository.MatchRepository;
import com.chessarena.repository.PlayerRepository;
import com.chessarena.repository.RatingHistoryRepository;
import com.chessarena.service.ClockService;
import com.chessarena.service.EloService;
import com.chessarena.service.GameService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class GameRulesAndClockTests {

    @Autowired private GameService gameService;
    @Autowired private ClockService clockService;
    @Autowired private EloService eloService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private MatchRepository matchRepository;
    @Autowired private ClockStateRepository clockStateRepository;
    @Autowired private RatingHistoryRepository ratingHistoryRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Player createTempPlayer(String name, int rating) {
        return playerRepository.save(new Player(
                name, name + "@test.dev", passwordEncoder.encode("secret"), name, Role.PLAYER, rating));
    }

    @Test
    void foolsMateFinishesGameAndUpdatesEloExactlyOnce() {
        Player w = createTempPlayer("fools_w_" + System.nanoTime(), 1300);
        Player b = createTempPlayer("fools_b_" + System.nanoTime(), 1300);

        Match match = gameService.createPvpMatch(w, b, TimeControl.BLITZ_5_0);

        gameService.makeHumanMove(match.getId(), w.getUsername(), "f2", "f3", null);
        gameService.makeHumanMove(match.getId(), b.getUsername(), "e7", "e5", null);
        gameService.makeHumanMove(match.getId(), w.getUsername(), "g2", "g4", null);
        GameStateResponse end = gameService.makeHumanMove(match.getId(), b.getUsername(), "d8", "h4", null);

        assertThat(end.status()).isEqualTo("COMPLETED");
        assertThat(end.result()).isEqualTo("BLACK_WIN");
        assertThat(end.terminationReason()).isEqualTo("CHECKMATE");
        assertThat(end.pgn()).contains("Qh4#");
        assertThat(end.whiteRatingDelta()).isNegative();
        assertThat(end.blackRatingDelta()).isPositive();

        // Calling applyMatchResultOnce again must be a no-op
        Match saved = matchRepository.findById(match.getId()).orElseThrow();
        eloService.applyMatchResultOnce(saved);

        assertThat(ratingHistoryRepository.findByPlayerOrderByRecordedAtAsc(w)).hasSize(1);
        assertThat(ratingHistoryRepository.findByPlayerOrderByRecordedAtAsc(b)).hasSize(1);
    }

    @Test
    void illegalMoveAndWrongTurnAreRejected() {
        Player w = createTempPlayer("ill_w_" + System.nanoTime(), 1200);
        Player b = createTempPlayer("ill_b_" + System.nanoTime(), 1200);
        Match match = gameService.createPvpMatch(w, b, TimeControl.BLITZ_3_0);

        assertThatThrownBy(() -> gameService.makeHumanMove(match.getId(), w.getUsername(), "e2", "e5", null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> gameService.makeHumanMove(match.getId(), b.getUsername(), "e7", "e5", null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void authoritativeClockTimeoutCompletesMatchAndRestoresState() {
        Player w = createTempPlayer("clk_w_" + System.nanoTime(), 1400);
        Player b = createTempPlayer("clk_b_" + System.nanoTime(), 1400);
        Match match = gameService.createPvpMatch(w, b, TimeControl.BULLET_1_0);

        ClockState clock = clockStateRepository.findByMatch(match).orElseThrow();
        clock.setWhiteTimeMs(10L);
        clock.setLastTickEpochMs(System.currentTimeMillis() - 5000L);
        clockStateRepository.save(clock);

        clockService.sweepExpiredClocks();

        GameStateResponse restored = gameService.getGameState(match.getId(), w.getUsername());
        assertThat(restored.status()).isEqualTo("COMPLETED");
        assertThat(restored.result()).isEqualTo("BLACK_WIN");
        assertThat(restored.terminationReason()).isEqualTo("TIMEOUT");
        assertThat(restored.whiteTimeRemainingMs()).isZero();
    }
}
