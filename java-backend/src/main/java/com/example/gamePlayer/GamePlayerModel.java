package com.example.gamePlayer;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class GamePlayerModel {

    private String gameId;
    private String userId;
    private String controllerId;
    private int playerOrder;
    private GamePlayerStatus status;
    private int gameRound;
    private int totalMoveTime;
    private boolean isEliminated;
    private LocalDateTime joinedAt;

}
