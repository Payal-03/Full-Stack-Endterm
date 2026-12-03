package com.chessarena.controller;

import com.chessarena.dto.MatchmakingRequest;
import com.chessarena.dto.MatchmakingStatusResponse;
import com.chessarena.dto.PracticeRequest;
import com.chessarena.model.Match;
import com.chessarena.model.Player;
import com.chessarena.model.TimeControl;
import com.chessarena.service.GameService;
import com.chessarena.service.MatchmakingService;
import com.chessarena.service.PlayerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class MatchmakingApiController {

    private final MatchmakingService matchmakingService;
    private final GameService gameService;
    private final PlayerService playerService;

    public MatchmakingApiController(MatchmakingService matchmakingService,
                                    GameService gameService,
                                    PlayerService playerService) {
        this.matchmakingService = matchmakingService;
        this.gameService = gameService;
        this.playerService = playerService;
    }

    @PostMapping("/api/matchmaking")
    public ResponseEntity<MatchmakingStatusResponse> joinQueue(@Valid @RequestBody MatchmakingRequest request,
                                                               Authentication auth) {
        return ResponseEntity.ok(matchmakingService.enqueue(auth.getName(), request.timeControlCode()));
    }

    @DeleteMapping("/api/matchmaking")
    public ResponseEntity<Map<String, String>> leaveQueue(Authentication auth) {
        matchmakingService.cancel(auth.getName());
        return ResponseEntity.ok(Map.of("status", "CANCELLED"));
    }

    @GetMapping("/api/matchmaking/status")
    public ResponseEntity<MatchmakingStatusResponse> queueStatus(Authentication auth) {
        return ResponseEntity.ok(matchmakingService.getStatus(auth.getName()));
    }

    @PostMapping("/api/practice")
    public ResponseEntity<Map<String, Object>> startAiPractice(@RequestBody PracticeRequest request,
                                                               Authentication auth) {
        Player player = playerService.getByUsernameOrThrow(auth.getName());
        TimeControl tc = TimeControl.fromCode(request.timeControlCode());
        Match match = gameService.createAiPracticeMatch(player, request.aiLevel(), request.color(), tc);
        return ResponseEntity.ok(Map.of(
                "matchId", match.getId(),
                "aiLevel", match.getAiLevel(),
                "timeControl", match.getTimeControlCode()
        ));
    }
}
