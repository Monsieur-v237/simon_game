package com.example.score;

import io.vertx.core.json.JsonObject;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ScoreModel {

    private String id;
    private String gameId;
    private String playerId;
    private int round;
    private int totalMoveTime;
    private LocalDateTime createdAt;

    public JsonObject toJsonObject() {
        return new JsonObject()
        .put("gameId", this.gameId)
        .put("playerId", this.playerId)
        .put("round", this.round)
        .put("totalMoveTime", this.totalMoveTime);
    }
}
