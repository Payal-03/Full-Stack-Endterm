package com.chessarena.controller;

import com.chessarena.model.Match;
import com.chessarena.model.Player;
import com.chessarena.model.TimeControl;
import com.chessarena.repository.PlayerRepository;
import com.chessarena.service.GameService;
import com.chessarena.service.MatchmakingService;
import com.chessarena.service.PlayerService;
import com.chessarena.service.StockfishService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@Controller
public class PageController {

    private final PlayerService playerService;
    private final GameService gameService;
    private final MatchmakingService matchmakingService;
    private final StockfishService stockfishService;
    private final PlayerRepository playerRepository;

    public PageController(PlayerService playerService,
                          GameService gameService,
                          MatchmakingService matchmakingService,
                          StockfishService stockfishService,
                          PlayerRepository playerRepository) {
        this.playerService = playerService;
        this.gameService = gameService;
        this.matchmakingService = matchmakingService;
        this.stockfishService = stockfishService;
        this.playerRepository = playerRepository;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/lobby";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register() {
        return "register";
    }

    @GetMapping("/lobby")
    public String lobby(Authentication auth, Model model) {
        Player current = auth != null ? playerRepository.findByUsername(auth.getName()).orElse(null) : null;
        List<Match> liveMatches = gameService.getLiveMatches();
        List<Match> recentMatches = gameService.getRecentMatches();
        List<Player> leaderboard = playerService.getLeaderboard();

        model.addAttribute("currentPlayer", current);
        model.addAttribute("timeControls", TimeControl.values());
        model.addAttribute("liveMatches", liveMatches);
        model.addAttribute("recentMatches", recentMatches);
        model.addAttribute("leaderboard", leaderboard);
        model.addAttribute("queueSize", matchmakingService.getQueueSize());
        model.addAttribute("externalStockfish", stockfishService.isExternalStockfishAvailable());
        return "lobby";
    }

    @GetMapping("/games/{id}")
    public String gamePage(@PathVariable Long id, Authentication auth, Model model) {
        String username = auth != null ? auth.getName() : null;
        Player current = username != null ? playerRepository.findByUsername(username).orElse(null) : null;
        model.addAttribute("matchId", id);
        model.addAttribute("currentPlayer", current);
        model.addAttribute("initialGameState", gameService.getGameState(id, username));
        return "game";
    }

    @GetMapping("/profile")
    public String myProfile(Authentication auth) {
        if (auth == null) return "redirect:/login";
        return "redirect:/players/" + auth.getName();
    }

    @GetMapping("/players/{username}")
    public String playerProfile(@PathVariable String username, Authentication auth, Model model) {
        Player current = auth != null ? playerRepository.findByUsername(auth.getName()).orElse(null) : null;
        model.addAttribute("currentPlayer", current);
        model.addAttribute("profile", playerService.getProfile(username));
        return "profile";
    }

    @GetMapping("/admin")
    public String adminDashboard(Authentication auth, Model model) {
        Player current = auth != null ? playerRepository.findByUsername(auth.getName()).orElse(null) : null;
        model.addAttribute("currentPlayer", current);
        model.addAttribute("players", playerRepository.findAllByOrderByRatingDesc());
        model.addAttribute("matches", gameService.getRecentMatches());
        model.addAttribute("queueSize", matchmakingService.getQueueSize());
        model.addAttribute("externalStockfish", stockfishService.isExternalStockfishAvailable());
        return "admin";
    }
}
