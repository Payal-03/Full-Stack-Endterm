package com.chessarena.dto;

import jakarta.validation.constraints.NotBlank;

public record MatchmakingRequest(
        @NotBlank String timeControlCode
) {}
