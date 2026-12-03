package com.chessarena.dto;

public record MoveDto(
        int ply,
        int moveNumber,
        String side,
        String uci,
        String san,
        String fenAfter,
        long timeLeftMs
) {}
