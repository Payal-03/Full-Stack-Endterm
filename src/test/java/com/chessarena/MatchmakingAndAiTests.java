package com.chessarena;

import com.chessarena.dto.AnalysisPointDto;
import com.chessarena.dto.GameStateResponse;
import com.chessarena.dto.MatchmakingStatusResponse;
import com.chessarena.model.Match;
import com.chessarena.model.Player;
import com.chessarena.model.Role;
import com.chessarena.model.TimeControl;
import com.chessarena.repository.PlayerRepository;
import com.chessarena.service.AnalysisService;
import com.chessarena.service.GameService;
import com.chessarena.service.MatchmakingService;
import com.chessarena.service.StockfishService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MatchmakingAndAiTests {

    @Autowired private MatchmakingService matchmakingService;
    @Autowired private GameService gameService;
    @Autowired private StockfishService stockfishService;
    @Autowired private AnalysisService analysisService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Player createTempPlayer(String name, int rating) {
        return playerRepository.save(new Player(
                name, name + "@mm.dev", passwordEncoder.encode("secret"), name, Role.PLAYER, rating));
    }

    @Test
    void matchmakingPairsPlayersWithCompatibleRatingAndTimeControl() {
        Player p1 = createTempPlayer("mm_p1_" + System.nanoTime(), 1500);
        Player p2 = createTempPlayer("mm_p2_" + System.nanoTime(), 1540);

        MatchmakingStatusResponse first = matchmakingService.enqueue(p1.getUsername(), "3+2");
        assertThat(first.status()).isEqualTo("QUEUED");

        MatchmakingStatusResponse second = matchmakingService.enqueue(p2.getUsername(), "3+2");
        assertThat(second.status()).isEqualTo("MATCHED");
        assertThat(second.matchId()).isNotNull();

        MatchmakingStatusResponse p1Status = matchmakingService.getStatus(p1.getUsername());
        assertThat(p1Status.status()).isEqualTo("MATCHED");
        assertThat(p1Status.matchId()).isEqualTo(second.matchId());
    }

    @Test
    void sixAiLevelsWorkAndGeneratePerMoveAnalysis() {
        Player human = createTempPlayer("ai_p_" + System.nanoTime(), 1250);
        for (int lvl = 1; lvl <= 6; lvl++) {
            var eval = stockfishService.chooseMoveAndEvaluate(Match.INITIAL_FEN, lvl);
            assertThat(eval.bestMoveUci()).isNotBlank();
        }

        Match aiMatch = gameService.createAiPracticeMatch(human, 2, "WHITE", TimeControl.BLITZ_5_0);
        gameService.makeHumanMove(aiMatch.getId(), human.getUsername(), "e2", "e4", null);
        GameStateResponse afterAi = gameService.playAiTurnNow(aiMatch.getId());

        assertThat(afterAi.moves()).hasSizeGreaterThanOrEqualTo(2);

        List<AnalysisPointDto> analysis = analysisService.analyzeMatchNow(aiMatch.getId());
        assertThat(analysis).hasSize(afterAi.moves().size());
    }
}
