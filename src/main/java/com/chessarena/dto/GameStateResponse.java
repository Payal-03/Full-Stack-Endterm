package com.chessarena.dto;

import java.util.List;

public record GameStateResponse(
        Long matchId,
        String status,
        String result,
        String terminationReason,
        boolean rated,
        boolean aiMatch,
        Integer aiLevel,
        String timeControlCode,
        long initialTimeMs,
        long incrementMs,
        String whiteUsername,
        String whiteDisplayName,
        Integer whiteRating,
        Integer whiteRatingDelta,
        String blackUsername,
        String blackDisplayName,
        Integer blackRating,
        Integer blackRatingDelta,
        String fen,
        String activeTurn,
        boolean inCheck,
        String drawOfferBy,
        long whiteTimeRemainingMs,
        long blackTimeRemainingMs,
        long serverEpochMs,
        String yourSide, // "WHITE", "BLACK", or "SPECTATOR"
        List<String> legalMovesUci,
        List<MoveDto> moves,
        List<AnalysisPointDto> analysis,
        String pgn,
        String errorMessage
) {}
