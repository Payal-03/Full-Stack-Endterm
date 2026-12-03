package com.chessarena.dto;

import java.time.Instant;

public record RatingHistoryDto(
        Long matchId,
        int ratingBefore,
        int ratingAfter,
        int delta,
        Instant recordedAt
) {}
