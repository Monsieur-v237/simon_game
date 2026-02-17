package com.example.game;

import jakarta.validation.constraints.NotNull;

public record GameRequest(
        @NotNull String hostId,
        @NotNull GameType type
) {
}
