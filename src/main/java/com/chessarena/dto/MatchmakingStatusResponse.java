package com.chessarena.dto;

public record MatchmakingStatusResponse(
        String status, // IDLE, QUEUED, MATCHED
        Long matchId,
        String timeControlCode,
        long waitedSeconds,
        String message
) {}
