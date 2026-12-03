package com.chessarena.dto;

public record MoveMessage(
        String from,
        String to,
        String promotion // optional: "q", "r", "b", "n"
) {}
