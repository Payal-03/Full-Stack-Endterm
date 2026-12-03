package com.chessarena.dto;

import java.util.List;

public record PlayerProfileResponse(
        String username,
        String displayName,
        String role,
        int rating,
        int gamesPlayed,
        int wins,
        int losses,
        int draws,
        String bio,
        List<RatingHistoryDto> ratingHistory,
        List<MatchSummaryDto> recentMatches
) {}
