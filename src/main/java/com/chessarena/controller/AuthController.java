package com.chessarena.controller;

import com.chessarena.dto.RegisterRequest;
import com.chessarena.model.Player;
import com.chessarena.service.PlayerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final PlayerService playerService;

    public AuthController(PlayerService playerService) {
        this.playerService = playerService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            Player created = playerService.registerPlayer(request);
            return ResponseEntity.ok(Map.of(
                    "username", created.getUsername(),
                    "displayName", created.getDisplayName(),
                    "role", created.getRole().name(),
                    "rating", created.getRating()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }
}
