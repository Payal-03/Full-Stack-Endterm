package com.chessarena.service;

import com.chessarena.dto.MatchmakingStatusResponse;
import com.chessarena.model.Match;
import com.chessarena.model.Player;
import com.chessarena.model.TimeControl;
import com.chessarena.repository.PlayerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class MatchmakingService {

    public record QueueTicket(String username, int rating, String timeControlCode, long enqueuedAtMs) {}

    private final PlayerRepository playerRepository;
    private final GameService gameService;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${chess.matchmaking.initial-range:150}")
    private int initialRange;

    @Value("${chess.matchmaking.expand-per-sec:25}")
    private int expandPerSec;

    private final Map<String, QueueTicket> waitingQueue = new ConcurrentHashMap<>();
    private final Map<String, Long> recentMatches = new ConcurrentHashMap<>();

    public MatchmakingService(PlayerRepository playerRepository,
                              GameService gameService,
                              SimpMessagingTemplate messagingTemplate) {
        this.playerRepository = playerRepository;
        this.gameService = gameService;
        this.messagingTemplate = messagingTemplate;
    }

    public synchronized MatchmakingStatusResponse enqueue(String username, String timeControlCode) {
        TimeControl tc = TimeControl.fromCode(timeControlCode);
        Player player = playerRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Player not found: " + username));

        recentMatches.remove(username);
        QueueTicket ticket = new QueueTicket(username, player.getRating(), tc.getCode(), System.currentTimeMillis());
        waitingQueue.put(username, ticket);

        Optional<Long> matchedId = tryPairPlayer(ticket);
        if (matchedId.isPresent()) {
            return new MatchmakingStatusResponse("MATCHED", matchedId.get(), tc.getCode(), 0, "Opponent found!");
        }
        return new MatchmakingStatusResponse("QUEUED", null, tc.getCode(), 0,
                "Searching for opponent (" + tc.getLabel() + ")...");
    }

    public synchronized void cancel(String username) {
        waitingQueue.remove(username);
        recentMatches.remove(username);
    }

    public synchronized MatchmakingStatusResponse getStatus(String username) {
        Long matchId = recentMatches.get(username);
        if (matchId != null) {
            return new MatchmakingStatusResponse("MATCHED", matchId, null, 0, "Match ready!");
        }
        QueueTicket ticket = waitingQueue.get(username);
        if (ticket == null) {
            return new MatchmakingStatusResponse("IDLE", null, null, 0, "Not in queue");
        }
        long waitedSec = Math.max(0L, (System.currentTimeMillis() - ticket.enqueuedAtMs()) / 1000L);
        return new MatchmakingStatusResponse("QUEUED", null, ticket.timeControlCode(), waitedSec,
                "Searching (" + waitedSec + "s)...");
    }

    @Scheduled(fixedDelay = 1000)
    public synchronized void sweepQueue() {
        List<QueueTicket> snapshot = new ArrayList<>(waitingQueue.values());
        snapshot.sort(Comparator.comparingLong(QueueTicket::enqueuedAtMs));
        for (QueueTicket ticket : snapshot) {
            if (waitingQueue.containsKey(ticket.username())) {
                tryPairPlayer(ticket);
            }
        }
    }

    private Optional<Long> tryPairPlayer(QueueTicket seeker) {
        long now = System.currentTimeMillis();
        QueueTicket bestOpponent = null;
        int smallestDiff = Integer.MAX_VALUE;

        for (QueueTicket candidate : waitingQueue.values()) {
            if (candidate.username().equals(seeker.username())) continue;
            if (!candidate.timeControlCode().equals(seeker.timeControlCode())) continue;

            long seekerWaitSec = Math.max(0L, (now - seeker.enqueuedAtMs()) / 1000L);
            long candWaitSec = Math.max(0L, (now - candidate.enqueuedAtMs()) / 1000L);
            long maxWait = Math.max(seekerWaitSec, candWaitSec);

            int allowedGap = (maxWait >= 15) ? 5000 : (int) (initialRange + maxWait * expandPerSec);
            int diff = Math.abs(seeker.rating() - candidate.rating());
            if (diff <= allowedGap && diff < smallestDiff) {
                smallestDiff = diff;
                bestOpponent = candidate;
            }
        }

        if (bestOpponent == null) {
            return Optional.empty();
        }

        waitingQueue.remove(seeker.username());
        waitingQueue.remove(bestOpponent.username());

        Player p1 = playerRepository.findByUsername(seeker.username()).orElseThrow();
        Player p2 = playerRepository.findByUsername(bestOpponent.username()).orElseThrow();
        boolean p1White = ThreadLocalRandom.current().nextBoolean();
        Player white = p1White ? p1 : p2;
        Player black = p1White ? p2 : p1;

        TimeControl tc = TimeControl.fromCode(seeker.timeControlCode());
        Match match = gameService.createPvpMatch(white, black, tc);

        recentMatches.put(white.getUsername(), match.getId());
        recentMatches.put(black.getUsername(), match.getId());

        MatchmakingStatusResponse notice = new MatchmakingStatusResponse(
                "MATCHED", match.getId(), tc.getCode(), 0, "Opponent found!");
        messagingTemplate.convertAndSend("/topic/matchmaking/" + white.getUsername(), notice);
        messagingTemplate.convertAndSend("/topic/matchmaking/" + black.getUsername(), notice);

        return Optional.of(match.getId());
    }

    public int getQueueSize() {
        return waitingQueue.size();
    }
}
