package com.chessarena.dto;

import java.time.Instant;

public record MatchSummaryDto(
        Long matchId,
        String whiteUsername,
        String blackUsername,
        boolean rated,
        boolean aiMatch,
        Integer aiLevel,
        String timeControlCode,
        String status,
        String result,
        String terminationReason,
        Instant startedAt,
        Instant endedAt
) {}
