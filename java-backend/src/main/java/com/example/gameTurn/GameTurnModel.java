package com.example.gameTurn;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GameTurnModel {

    private String id;
    private String gameId;
    private String playerId;
    private int turnNumber;
    private String[] generatedSequence;
    private int sequenceLength;
    private String[] playedSequence;
    private int moveTime;
    private LocalDateTime createdAt;

}
