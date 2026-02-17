package com.example.game;

public enum GameType {
    SOLO,
    MULTIPLAYER;


    public static GameType stringToType(String type) {
        return switch (type.toUpperCase()) {
            case "SOLO" -> SOLO;
            case "MULTIPLAYER" -> MULTIPLAYER;
            default -> null;
        };
    }
}
