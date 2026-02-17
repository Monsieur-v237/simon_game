package com.example.game;

public enum GameStatus {
    PENDING,
    IN_PROGRESS,
    FINISHED;


    public static GameStatus stringToStatus(String status) {
        for (GameStatus gameStatus : GameStatus.values()) {
            if (gameStatus.name().equalsIgnoreCase(status)) {
                return gameStatus;
            }
        }
        throw new IllegalArgumentException("Unknown status: " + status);
    }
}
