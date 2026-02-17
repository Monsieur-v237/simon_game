package com.example.gamePlayer;

public enum GamePlayerStatus {
    READY,
    NOT_READY;

    public static GamePlayerStatus fromStringToStatus(String status) {
        try {
            return GamePlayerStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid game player status: " + status);
        }
    }
}
