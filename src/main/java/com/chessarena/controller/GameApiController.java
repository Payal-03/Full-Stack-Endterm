package com.chessarena.controller;

import com.chessarena.dto.AnalysisPointDto;
import com.chessarena.dto.GameStateResponse;
import com.chessarena.dto.MoveMessage;
import com.chessarena.service.AnalysisService;
import com.chessarena.service.GameService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/games")
public class GameApiController {

    private final GameService gameService;
    private final AnalysisService analysisService;

    public GameApiController(GameService gameService, AnalysisService analysisService) {
        this.gameService = gameService;
        this.analysisService = analysisService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<GameStateResponse> getGame(@PathVariable Long id, Authentication auth) {
        String username = auth != null ? auth.getName() : null;
        return ResponseEntity.ok(gameService.getGameState(id, username));
    }

    @GetMapping("/{id}/pgn")
    public ResponseEntity<String> downloadPgn(@PathVariable Long id) {
        String pgn = gameService.getPgn(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"chessarena-game-" + id + ".pgn\"")
                .contentType(MediaType.parseMediaType("application/x-chess-pgn;charset=UTF-8"))
                .body(pgn);
    }

    @PostMapping("/{id}/move")
    public ResponseEntity<?> makeMoveRest(@PathVariable Long id,
                                          @RequestBody MoveMessage move,
                                          Authentication auth) {
        try {
            return ResponseEntity.ok(
                    gameService.makeHumanMove(id, auth.getName(), move.from(), move.to(), move.promotion()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/{id}/resign")
    public ResponseEntity<?> resign(@PathVariable Long id, Authentication auth) {
        try {
            return ResponseEntity.ok(gameService.resign(id, auth.getName()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/{id}/draw-offer")
    public ResponseEntity<?> offerDraw(@PathVariable Long id, Authentication auth) {
        try {
            return ResponseEntity.ok(gameService.offerDraw(id, auth.getName()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/{id}/draw-accept")
    public ResponseEntity<?> acceptDraw(@PathVariable Long id, Authentication auth) {
        try {
            return ResponseEntity.ok(gameService.acceptDraw(id, auth.getName()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/{id}/analyze")
    public ResponseEntity<List<AnalysisPointDto>> analyzeGame(@PathVariable Long id) {
        return ResponseEntity.ok(analysisService.analyzeMatchNow(id));
    }
}
