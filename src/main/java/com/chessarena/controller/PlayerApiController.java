package com.chessarena.controller;

import com.chessarena.dto.PlayerProfileResponse;
import com.chessarena.model.Player;
import com.chessarena.service.PlayerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class PlayerApiController {

    private final PlayerService playerService;

    public PlayerApiController(PlayerService playerService) {
        this.playerService = playerService;
    }

    @GetMapping("/api/players/{username}")
    public ResponseEntity<PlayerProfileResponse> getProfile(@PathVariable String username) {
        return ResponseEntity.ok(playerService.getProfile(username));
    }

    @GetMapping("/api/leaderboard")
    public ResponseEntity<List<Map<String, Object>>> getLeaderboard() {
        List<Map<String, Object>> board = playerService.getLeaderboard().stream()
                .map(p -> Map.<String, Object>of(
                        "username", p.getUsername(),
                        "displayName", p.getDisplayName(),
                        "rating", p.getRating(),
                        "gamesPlayed", p.getGamesPlayed(),
                        "wins", p.getWins(),
                        "losses", p.getLosses(),
                        "draws", p.getDraws()
                ))
                .toList();
        return ResponseEntity.ok(board);
    }
}
