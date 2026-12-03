package com.chessarena.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 30) String username,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 4, max = 64) String password,
        @NotBlank @Size(min = 2, max = 50) String displayName,
        String role // "PLAYER" or "SPECTATOR"
) {}
