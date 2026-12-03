package com.chessarena.controller;

import com.chessarena.dto.MoveMessage;
import com.chessarena.service.GameService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;

@Controller
public class GameWebSocketController {

    private final GameService gameService;
    private final SimpMessagingTemplate messagingTemplate;

    public GameWebSocketController(GameService gameService, SimpMessagingTemplate messagingTemplate) {
        this.gameService = gameService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/games/{id}/move")
    public void handleMove(@DestinationVariable Long id,
                           MoveMessage moveMessage,
                           Principal principal) {
        if (principal == null) {
            return;
        }
        try {
            gameService.makeHumanMove(id, principal.getName(),
                    moveMessage.from(), moveMessage.to(), moveMessage.promotion());
        } catch (Exception ex) {
            messagingTemplate.convertAndSendToUser(
                    principal.getName(),
                    "/queue/errors",
                    Map.of("matchId", id, "error", ex.getMessage())
            );
        }
    }
}
