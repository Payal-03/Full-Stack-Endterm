package com.chessarena.config;

import com.chessarena.model.*;
import com.chessarena.repository.*;
import com.chessarena.service.ChessEngineService;
import com.chessarena.service.EloService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private final PlayerRepository playerRepository;
    private final MatchRepository matchRepository;
    private final MoveRepository moveRepository;
    private final ClockStateRepository clockStateRepository;
    private final AnalysisRepository analysisRepository;
    private final ChessEngineService chessEngineService;
    private final EloService eloService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(PlayerRepository playerRepository,
                      MatchRepository matchRepository,
                      MoveRepository moveRepository,
                      ClockStateRepository clockStateRepository,
                      AnalysisRepository analysisRepository,
                      ChessEngineService chessEngineService,
                      EloService eloService,
                      PasswordEncoder passwordEncoder) {
        this.playerRepository = playerRepository;
        this.matchRepository = matchRepository;
        this.moveRepository = moveRepository;
        this.clockStateRepository = clockStateRepository;
        this.analysisRepository = analysisRepository;
        this.chessEngineService = chessEngineService;
        this.eloService = eloService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (playerRepository.count() > 0) {
            return;
        }

        Player alice = playerRepository.save(new Player(
                "alice", "alice@chessarena.dev", passwordEncoder.encode("pass123"),
                "Alice (Grandmaster)", Role.PLAYER, 1450));
        Player bob = playerRepository.save(new Player(
                "bob", "bob@chessarena.dev", passwordEncoder.encode("pass123"),
                "Bob (Tactician)", Role.PLAYER, 1420));
        Player carol = playerRepository.save(new Player(
                "carol", "carol@chessarena.dev", passwordEncoder.encode("pass123"),
                "Carol (Blitz Pro)", Role.PLAYER, 1610));
        playerRepository.save(new Player(
                "spectator", "spectator@chessarena.dev", passwordEncoder.encode("pass123"),
                "Arena Spectator", Role.SPECTATOR, 1200));
        playerRepository.save(new Player(
                "admin", "admin@chessarena.dev", passwordEncoder.encode("admin123"),
                "Arena Arbiter", Role.ADMIN, 1800));

        // Seed a realistic completed match (Scholar's / Italian tactical miniature) for instant Replay + Eval Chart demo
        Match demoMatch = new Match();
        demoMatch.setWhitePlayer(alice);
        demoMatch.setBlackPlayer(bob);
        demoMatch.setRated(true);
        demoMatch.setAiMatch(false);
        demoMatch.setTimeControlCode(TimeControl.BLITZ_5_0.getCode());
        demoMatch.setInitialTimeMs(TimeControl.BLITZ_5_0.getInitialTimeMs());
        demoMatch.setIncrementMs(TimeControl.BLITZ_5_0.getIncrementMs());
        demoMatch.setWhiteRatingBefore(alice.getRating());
        demoMatch.setBlackRatingBefore(bob.getRating());
        demoMatch = matchRepository.save(demoMatch);

        String[][] demoUcis = {
                {"e2", "e4"}, {"e7", "e5"},
                {"f1", "c4"}, {"b8", "c6"},
                {"d1", "h5"}, {"g8", "f6"},
                {"h5", "f7"}
        };
        int[] demoEval = {28, 22, 35, 30, -45, 9200, 9900};
        String[] demoClasses = {"BEST", "GOOD", "GOOD", "GOOD", "INACCURACY", "BLUNDER", "BEST"};

        List<Move> savedMoves = new ArrayList<>();
        long wClock = 296_000L;
        long bClock = 295_000L;
        for (int i = 0; i < demoUcis.length; i++) {
            var applied = chessEngineService.validateAndApplyMove(savedMoves, demoUcis[i][0], demoUcis[i][1], null);
            String side = (i % 2 == 0) ? "WHITE" : "BLACK";
            long timeLeft = "WHITE".equals(side) ? (wClock -= 3000) : (bClock -= 4000);
            Move mv = moveRepository.save(new Move(
                    demoMatch, i + 1, (i / 2) + 1, side,
                    applied.uci(), applied.san(), applied.fenAfter(), timeLeft));
            savedMoves.add(mv);

            analysisRepository.save(new Analysis(
                    demoMatch, mv.getPly(), mv.getSan(), demoEval[i],
                    demoEval[i] > 9000 ? 1 : null, mv.getUci(), demoClasses[i], "Seeded Master Review"
            ));

            demoMatch.setCurrentFen(applied.fenAfter());
            if (applied.gameOver()) {
                demoMatch.setStatus(MatchStatus.COMPLETED);
                demoMatch.setResult(applied.result());
                demoMatch.setTerminationReason(applied.terminationReason());
                demoMatch.setEndedAt(Instant.now());
            }
        }

        ClockState clock = new ClockState(demoMatch, demoMatch.getInitialTimeMs(), demoMatch.getIncrementMs());
        clock.setWhiteTimeMs(wClock);
        clock.setBlackTimeMs(bClock);
        clock.setRunning(false);
        clockStateRepository.save(clock);

        demoMatch.setPgn(chessEngineService.buildPgn(demoMatch, savedMoves));
        matchRepository.save(demoMatch);
        eloService.applyMatchResultOnce(demoMatch);

        // Seed an active live match between carol & bob so spectators can immediately watch a live board
        Match liveMatch = new Match();
        liveMatch.setWhitePlayer(carol);
        liveMatch.setBlackPlayer(bob);
        liveMatch.setRated(true);
        liveMatch.setAiMatch(false);
        liveMatch.setTimeControlCode(TimeControl.RAPID_10_5.getCode());
        liveMatch.setInitialTimeMs(TimeControl.RAPID_10_5.getInitialTimeMs());
        liveMatch.setIncrementMs(TimeControl.RAPID_10_5.getIncrementMs());
        liveMatch.setWhiteRatingBefore(carol.getRating());
        liveMatch.setBlackRatingBefore(bob.getRating());
        liveMatch = matchRepository.save(liveMatch);

        List<Move> liveMoves = new ArrayList<>();
        String[][] opening = {{"d2", "d4"}, {"d7", "d5"}, {"c2", "c4"}};
        for (int i = 0; i < opening.length; i++) {
            var applied = chessEngineService.validateAndApplyMove(liveMoves, opening[i][0], opening[i][1], null);
            String side = (i % 2 == 0) ? "WHITE" : "BLACK";
            Move mv = moveRepository.save(new Move(
                    liveMatch, i + 1, (i / 2) + 1, side,
                    applied.uci(), applied.san(), applied.fenAfter(), 595_000L));
            liveMoves.add(mv);
            liveMatch.setCurrentFen(applied.fenAfter());
        }
        ClockState liveClock = new ClockState(liveMatch, liveMatch.getInitialTimeMs(), liveMatch.getIncrementMs());
        liveClock.setActiveTurn("BLACK");
        liveClock.setWhiteTimeMs(594_000L);
        liveClock.setBlackTimeMs(597_000L);
        clockStateRepository.save(liveClock);
        liveMatch.setPgn(chessEngineService.buildPgn(liveMatch, liveMoves));
        matchRepository.save(liveMatch);
    }
}
