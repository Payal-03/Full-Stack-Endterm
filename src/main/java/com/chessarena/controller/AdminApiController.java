package com.chessarena.controller;

import com.chessarena.dto.GameStateResponse;
import com.chessarena.model.Player;
import com.chessarena.repository.PlayerRepository;
import com.chessarena.service.GameService;
import com.chessarena.service.MatchmakingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminApiController {

    private final PlayerRepository playerRepository;
    private final GameService gameService;
    private final MatchmakingService matchmakingService;

    public AdminApiController(PlayerRepository playerRepository,
                              GameService gameService,
                              MatchmakingService matchmakingService) {
        this.playerRepository = playerRepository;
        this.gameService = gameService;
        this.matchmakingService = matchmakingService;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        return ResponseEntity.ok(Map.of(
                "totalPlayers", playerRepository.count(),
                "activeMatches", gameService.getLiveMatches().size(),
                "queueSize", matchmakingService.getQueueSize()
        ));
    }

    @PostMapping("/players/{id}/toggle-ban")
    public ResponseEntity<Map<String, Object>> toggleBan(@PathVariable Long id) {
        Player player = playerRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Player not found: " + id));
        player.setBanned(!player.isBanned());
        playerRepository.save(player);
        return ResponseEntity.ok(Map.of("id", player.getId(), "banned", player.isBanned()));
    }

    @PostMapping("/games/{id}/abort")
    public ResponseEntity<GameStateResponse> abortMatch(@PathVariable Long id) {
        return ResponseEntity.ok(gameService.abortByAdmin(id));
    }
}
