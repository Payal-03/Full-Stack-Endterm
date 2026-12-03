package com.chessarena.dto;

public record EngineEvalResult(
        String bestMoveUci,
        int evalCp,
        Integer mateIn,
        String engineSource
) {}
