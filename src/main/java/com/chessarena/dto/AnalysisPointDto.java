package com.chessarena.dto;

public record AnalysisPointDto(
        int ply,
        String san,
        int evalCp,
        Integer mateIn,
        String bestMoveUci,
        String classification,
        String engineSource
) {}
