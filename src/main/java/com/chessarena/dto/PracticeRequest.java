package com.chessarena.dto;

public record PracticeRequest(
        int aiLevel,          // 1..6
        String color,         // "WHITE", "BLACK", or "RANDOM"
        String timeControlCode
) {}
