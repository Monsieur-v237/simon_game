package com.example.gameTurn;

import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GameTurnRequest {

    private String playerId;
    private String[] generatedSequence;
    private String[] playedSequence;
    private int moveTime;
}
