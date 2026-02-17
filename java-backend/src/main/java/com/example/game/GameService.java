package com.example.game;

import com.example.gamePlayer.GamePlayerModel;
import com.example.gamePlayer.GamePlayerRepository;
import com.example.gamePlayer.GamePlayerService;
import com.example.gamePlayer.GamePlayerStatus;
import com.example.gameTurn.GameTurnModel;
import com.example.gameTurn.GameTurnRepository;
import com.example.gameTurn.GameTurnRequest;
import com.example.score.ScoreModel;
import com.example.score.ScoreRepository;
import com.example.user.UserRepository;
import io.vertx.core.AsyncResult;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);
    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final GameTurnRepository gameTurnRepository;
    private final ScoreRepository scoreRepository;
    private final GamePlayerService gamePlayerService;

    public GameService() {
        this.gameRepository = new GameRepository();
        this.userRepository = new UserRepository();
        this.gamePlayerRepository = new GamePlayerRepository();
        this.gameTurnRepository = new GameTurnRepository();
        this.scoreRepository = new ScoreRepository();
        this.gamePlayerService = new GamePlayerService();

    }

    public void createGame(GameRequest gameRequest, Handler<AsyncResult<JsonObject>> resultHandler) {
        final String[] username = new String[1];
        // Validate hostId
        userRepository.getUserById(gameRequest.hostId(), res -> {
            if (res.succeeded()) {
                JsonObject user = res.result();
                log.info("User found: {}", user.encodePrettily());
                username[0] = user.getString("username");
                log.info("Username: {}", username[0]);
            } else {
                resultHandler.handle(Future.failedFuture(res.cause()));
            }
        });

        final String[] gameId = new String[1];
        // Delegate game creation to repository
        gameRepository.createGame(gameRequest, res -> {
            if (res.succeeded()) {
                log.info("Game created successfully: {}", res.result().encodePrettily());
                gameId[0] = res.result().getString("gameId");
                log.info("Game ID: {}", gameId[0]);

                // join the game after creation
                gamePlayerRepository.joinGame(gameId[0], gameRequest.hostId(), "Web-controller", username[0], resp -> {
                    if (resp.failed()) resultHandler.handle(Future.failedFuture(resp.cause()));
                });

                resultHandler.handle(Future.succeededFuture(res.result()));
            }
        });

    }

    public void startGame(String gameId, Handler<AsyncResult<JsonObject>> resultHandler) {
        // Validate gameId
        gameRepository.getGameById(gameId, res -> {
            if (res.succeeded()) {
                JsonObject game = res.result();
                log.info("Game found: {}", game.encodePrettily());

                if (!game.getString("status").equals(GameStatus.PENDING.toString())) {
                    resultHandler.handle(Future.failedFuture(new RuntimeException("Game is already in progress or finished")));
                    return;
                }

                gamePlayerRepository.getAllPlayers(gameId)
                        .onSuccess(players -> {
                            log.info("Players found for game {}: {}", gameId, players.size());
                            for (GamePlayerModel player : players) {
                                if (player.getStatus() != GamePlayerStatus.READY) {
                                    resultHandler.handle(Future.failedFuture(new IllegalArgumentException("All players must be ready to start the game.")));
                                    return;
                                }
                            }
                            // Update game status to STARTED
                            gameRepository.updateGameStatus(gameId, GameStatus.IN_PROGRESS, updateRes -> {
                                if (updateRes.succeeded()) {
                                    log.info("Game started successfully with ID: {}", gameId);
                                    resultHandler.handle(Future.succeededFuture(updateRes.result()));
                                } else {
                                    resultHandler.handle(Future.failedFuture(updateRes.cause()));
                                }
                            });
                        })

                .onFailure(err -> {;
                            log.error("Failed to get players for game {}: {}", gameId, err.getMessage());
                            resultHandler.handle(Future.failedFuture(err));
                        });

            } else {
                resultHandler.handle(Future.failedFuture(res.cause()));
            }
        });
    }


    public void handleGameTurn(String gameId, GameTurnRequest turnRequest, Handler<AsyncResult<JsonObject>> resultHandler) {
        // Validate gameId
        gameRepository.getGameById(gameId, gameRes -> {
            if (gameRes.succeeded()) {
                JsonObject game = gameRes.result();

                if (!game.getString("status").equals(GameStatus.IN_PROGRESS.toString())) {
                    resultHandler.handle(Future.failedFuture(new RuntimeException("Game is not in progress or has already finished.")));
                    return;
                }

                // Validate playerId
                gamePlayerRepository.getGamePlayer(turnRequest.getPlayerId(), gameId)
                        .onSuccess(player -> {
                            String[] generatedSequence = turnRequest.getGeneratedSequence();
                            String[] playedSequence = turnRequest.getPlayedSequence();
                            int moveTime = turnRequest.getMoveTime();

                            GameTurnModel gameTurn = GameTurnModel.builder()
                                    .id(UUID.randomUUID().toString())
                                    .gameId(gameId)
                                    .playerId(turnRequest.getPlayerId())
                                    .turnNumber(player.getGameRound() +1)
                                    .generatedSequence(generatedSequence)
                                    .sequenceLength(generatedSequence.length)
                                    .playedSequence(playedSequence)
                                    .moveTime(moveTime)
                                    .build();

                            // Save the game turn
                            gameTurnRepository.saveTurn(gameTurn)
                                    .onFailure(err -> {
                                        log.error("Failed to save game turn for player {} in game {}: {}", turnRequest.getPlayerId(), gameId, err.getMessage());
                                        resultHandler.handle(Future.failedFuture(err));
                                    });

                            // Update score for the player
                            ScoreModel score = ScoreModel.builder()
                                    .id(UUID.randomUUID().toString())
                                    .gameId(gameId)
                                    .playerId(turnRequest.getPlayerId())
                                    .round(player.getGameRound() + 1)
                                    .totalMoveTime(player.getTotalMoveTime() + moveTime)
                                    .createdAt(LocalDateTime.now())
                                    .build();
                            scoreRepository.updatePlayerScore(score)
                                    .onFailure(err -> {
                                        log.error("Failed to update score for player {} in game {}: {}", turnRequest.getPlayerId(), gameId, err.getMessage());
                                        resultHandler.handle(Future.failedFuture(err));
                                    });

                            // Verify if the played sequence matches the generated sequence
                            boolean isCorrect = true;
                            if (playedSequence.length != generatedSequence.length) {
                                isCorrect = false;
                            } else {
                                for (int i = 0; i < playedSequence.length; i++) {
                                    if (!playedSequence[i].equals(generatedSequence[i])) {
                                        isCorrect = false;
                                        break;
                                    }
                                }
                            }

                            // Update player based on correctness
                            player.setGameRound(player.getGameRound() + 1);
                            log.info("Previous total move time: {}, move time: {}, New total move time: {}", player.getTotalMoveTime(), moveTime, player.getTotalMoveTime() + moveTime);
                            player.setTotalMoveTime(player.getTotalMoveTime() + moveTime);
                            player.setEliminated(!isCorrect);
                            boolean finalIsCorrect = isCorrect;

                            gamePlayerRepository.updateGamePlayer(player)
                                    .onSuccess(player1 -> {
                                        if (finalIsCorrect) {
                                            log.info("Player {} in game {} played correctly", turnRequest.getPlayerId(), gameId);
                                            getTurnResponse(gameId, player.isEliminated(), false)
                                                    .onSuccess(response -> {
                                                        log.info("Turn processed successfully for player {} in game {}: {}", turnRequest.getPlayerId(), gameId, response.encodePrettily());
                                                        resultHandler.handle(Future.succeededFuture(response));
                                                    })
                                                    .onFailure(err -> {
                                                        log.error("Failed to get turn response for player {} in game {}: {}", turnRequest.getPlayerId(), gameId, err.getMessage());
                                                        resultHandler.handle(Future.failedFuture(err));
                                                    });

                                        }else {
                                            log.info("Player {} in game {} played incorrectly and is now eliminated", turnRequest.getPlayerId(), gameId);
                                            // Check if the game is over
                                            isGameOver(gameId)
                                                    .onSuccess(gameOver -> {
                                                        if (gameOver) {
                                                            log.info("Game over for gameId: {}", gameId);
                                                            // Update game status to FINISHED
                                                            gameRepository.updateGameStatus(gameId, GameStatus.FINISHED, updateRes -> {
                                                                if (updateRes.succeeded()) {
                                                                    log.info("Game finished successfully with ID: {}", gameId);
                                                                } else {
                                                                    log.error("Failed to update game status to FINISHED for gameId {}: {}", gameId, updateRes.cause().getMessage());
                                                                    resultHandler.handle(Future.failedFuture(updateRes.cause()));
                                                                }
                                                            });
                                                        }

                                                        getTurnResponse(gameId, player.isEliminated(), gameOver)
                                                                .onSuccess(response -> {
                                                                    log.info("Turn processed successfully for player {} in game {}: {}", turnRequest.getPlayerId(), gameId, response.encodePrettily());
                                                                    resultHandler.handle(Future.succeededFuture(response));
                                                                })
                                                                .onFailure(err -> {
                                                                    log.error("Failed to get turn response for player {} in game {}: {}", turnRequest.getPlayerId(), gameId, err.getMessage());
                                                                    resultHandler.handle(Future.failedFuture(err));
                                                                });

                                                    })
                                                    .onFailure(err -> {
                                                        log.error("Failed to check if game is over for game {}: {}", gameId, err.getMessage());
                                                        resultHandler.handle(Future.failedFuture(err));
                                                    });
                                        }

                                    })
                                    .onFailure(err -> {
                                        log.error("Failed to update player {} in game {}: {}", turnRequest.getPlayerId(), gameId, err.getMessage());
                                        resultHandler.handle(Future.failedFuture(err));
                                    });

                        })
                        .onFailure(err -> {
                            log.error("Failed to get player {} in game {}: {}", turnRequest.getPlayerId(), gameId, err.getMessage());
                            resultHandler.handle(Future.failedFuture(err));
                        });

            } else {
                resultHandler.handle(Future.failedFuture(gameRes.cause()));
            }
        });
    }


    /**
     * Generates a random sequence of colors based on the current game round.
     * The sequence length increases with higher round numbers, starting with 2 colors at round 0.
     * 
     * @param round The current game round
     * @return JsonObject containing the generated color sequence
     */
    public JsonObject generateNextColorSequence(int round, String nextPlayerId) {
        // Available colors for the sequence
        String[] colors = {"green", "red", "yellow", "blue"};

        // Calculate sequence length based on the round number
        // Start with 2 colors at round 0 and increase
        int sequenceLength = 2 + round;

        // Generate the random color sequence
        JsonArray sequence = new JsonArray();
        for (int i = 0; i < sequenceLength; i++) {
            int randomIndex = (int) (Math.random() * colors.length);
            sequence.add(colors[randomIndex]);
        }

        // Create and return JsonObject with the sequence
        JsonObject result = new JsonObject();
        result.put("round", round +1);
        result.put("nextPlayerId", nextPlayerId);
        result.put("sequenceLength", sequenceLength);
        result.put("sequence", sequence);

        log.info("Generated color sequence for round {}: {}", round, String.join(", ", sequence.encodePrettily()));

        return result;
    }

    public Future<JsonObject> getTurnResponse(String gameId, boolean isPlayerEliminated, boolean isGameOver) {
        return Future.future(promise -> {
            gamePlayerService.getNextPlayer(gameId)
                    .onSuccess(nextPlayer -> {
                        JsonObject response = new JsonObject();
                        JsonObject nextColorSequence;

                        if (nextPlayer != null) {
                            // Generate the next color sequence
                            nextColorSequence = generateNextColorSequence(nextPlayer.getGameRound(), nextPlayer.getUserId());
                            log.info("Generated next color sequence: {}", nextColorSequence.encodePrettily());
                        } else {
                            nextColorSequence = new JsonObject();
                        }

                        // Get all players scores
                        scoreRepository.getAllPlayerScores(gameId)
                                .onSuccess(scores -> {
                                    log.info("Scores retrieved for game {}: {}", gameId, scores.size());

                                    // Prepare the response
                                    JsonArray scoresJsonArray = new JsonArray();
                                    scores.forEach(score -> scoresJsonArray.add(score.toJsonObject()));
                                    response
                                            .put("gameId", gameId)
                                            .put("nextColorSequence", nextColorSequence)
                                            .put("scores", scoresJsonArray)
                                            .put("isPlayerEliminated", isPlayerEliminated)
                                            .put("isGameOver", isGameOver);

                                    log.info("Game turn processed successfully for gameId: {}", gameId);
                                    promise.complete(response);

                                }).onFailure(err -> {
                                    log.error("Failed to get scores for game {}: {}", gameId, err.getMessage());
                                    promise.fail(err);
                                });

                    }).onFailure(err -> {
                        log.error("Failed to get next player for game {}: {}", gameId, err.getMessage());
                        promise.fail(err);
                    });
        });
    }

    public Future<Boolean> isGameOver(String gameId) {
        log.debug("Checking if game is over for gameId: {}", gameId);

        return Future.future(promise -> {
            gamePlayerRepository.getAllPlayers(gameId)
                .onSuccess(players -> {
                    boolean allEliminated = players.stream().allMatch(GamePlayerModel::isEliminated);
                    log.debug("All players eliminated: {}", allEliminated);
                    promise.complete(allEliminated);
                })
                .onFailure(promise::fail);
        });
    }

}
