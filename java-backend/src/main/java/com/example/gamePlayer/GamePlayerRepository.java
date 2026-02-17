package com.example.gamePlayer;

import com.example.database.DatabaseClient;
import io.vertx.core.AsyncResult;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.Tuple;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;

@Slf4j
public class GamePlayerRepository {

    // Database connection pool
    private final JDBCPool jdbcPool;
    private final Vertx vertx;

    public GamePlayerRepository() {
        this.jdbcPool = DatabaseClient.getInstance();
        this.vertx = Vertx.currentContext() != null ? Vertx.currentContext().owner() : Vertx.vertx();
    }

    public Future<GamePlayerModel> getGamePlayer(String playerId, String gameId) {
        // Prepare the SQL statement
        String sql = "SELECT * FROM game_players WHERE user_id = ? AND game_id = ?";

        // Execute select query
        return Future.future(promise -> jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(playerId, gameId), ar -> {
                    if (ar.succeeded()) {
                        if (ar.result().size() > 0) {
                            Row row = ar.result().iterator().next();
                            GamePlayerModel gamePlayer = GamePlayerModel.builder()
                                    .gameId(row.getString("game_id"))
                                    .userId(row.getString("user_id"))
                                    .playerOrder(row.getInteger("player_order"))
                                    .gameRound(row.getInteger("game_round"))
                                    .totalMoveTime(row.getInteger("total_move_time"))
                                    .isEliminated(row.getBoolean("is_eliminated"))
                                    .status(GamePlayerStatus.valueOf(row.getString("status")))
                                    .build();
                            promise.complete(gamePlayer);
                        } else {
                            promise.fail(new NoSuchElementException("No player found with id: " + playerId));
                        }
                    } else {
                        promise.fail(ar.cause());
                    }
                }));
    }

    public void joinGame(String gameId, String userId, String controllerId, String username, Handler<AsyncResult<JsonObject>> resultHandler) {

    // Prepare the object GamePlayerModel
    GamePlayerModel gamePlayerModel = GamePlayerModel.builder()
            .gameId(gameId)
            .userId(userId)
            .controllerId(controllerId)
            .joinedAt(LocalDateTime.now())
            .build();

    // Première étape : vérifier si le joueur existe déjà
    String checkExistingSql = "SELECT COUNT(*) as player_count FROM game_players WHERE game_id = ? AND user_id = ?";

    jdbcPool.preparedQuery(checkExistingSql)
            .execute(Tuple.of(gameId, userId), checkAr -> {
                if (checkAr.failed()) {
                    log.error("Error checking existing player: {}", checkAr.cause().getMessage());
                    resultHandler.handle(Future.failedFuture(checkAr.cause()));
                    return;
                }

                int existingCount = checkAr.result().iterator().next().getInteger("player_count");
                
                if (existingCount > 0) {
                    // Joueur déjà dans le jeu
                    String errorMsg = username + " with ID: " + userId  + " is already in game: " + gameId;
                    log.warn("Attempted duplicate join: {}", errorMsg);
                    resultHandler.handle(Future.failedFuture(new IllegalArgumentException(errorMsg)));
                    return;
                }

                // Deuxième étape : obtenir le prochain order
                String getNextOrderSql = "SELECT COALESCE(MAX(player_order), 0) + 1 as next_order FROM game_players WHERE game_id = ?";
                
                jdbcPool.preparedQuery(getNextOrderSql)
                        .execute(Tuple.of(gameId), orderAr -> {
                            if (orderAr.failed()) {
                                log.error("Error getting next player order: {}", orderAr.cause().getMessage());
                                resultHandler.handle(Future.failedFuture(orderAr.cause()));
                                return;
                            }

                            int nextOrder = orderAr.result().iterator().next().getInteger("next_order");

                            // Troisième étape : insérer le joueur
                            String insertSql = "INSERT INTO game_players (game_id, user_id, controller_id, player_order, joined_at) VALUES (?, ?, ?, ?, ?)";
                            
                            jdbcPool.preparedQuery(insertSql)
                                    .execute(Tuple.of(gameId, userId, controllerId, nextOrder, LocalDateTime.now()), insertAr -> {
                                        if (insertAr.succeeded()) {
                                            // Succès - créer la réponse
                                            JsonObject response = new JsonObject();
                                            response.put("message", username + " joined the game successfully");
                                            response.put("userId", userId);
                                            response.put("controllerId", controllerId);
                                            response.put("username", username);
                                            response.put("playerOrder", nextOrder);
                                            response.put("status", GamePlayerStatus.NOT_READY.name());
                                            response.put("isEliminated", false);
                                            response.put("gameId", gameId);

                                            log.info("Player {} successfully joined game {} with order {}", username, gameId, nextOrder);
                                            resultHandler.handle(Future.succeededFuture(response));
                                            
                                        } else {
                                            // Gérer les erreurs d'insertion
                                            String errorMessage = insertAr.cause().getMessage();
                                            
                                            if (errorMessage.contains("Duplicate entry") || errorMessage.contains("PRIMARY")) {
                                                String duplicateMsg = username + " with ID: " + userId  + " is already in game: " + gameId;
                                                log.warn("Database constraint violation - duplicate join attempt: {}", duplicateMsg);
                                                resultHandler.handle(Future.failedFuture(new IllegalArgumentException(duplicateMsg)));
                                            } else {
                                                log.error("Database error during join for player {} in game {}: {}", username, gameId, errorMessage);
                                                resultHandler.handle(Future.failedFuture(insertAr.cause()));
                                            }
                                        }
                                    });
                        });
            });
}

private void executeWithRetry(String sql, Tuple params, int maxRetries, String username, String gameId, Handler<AsyncResult<JsonObject>> resultHandler) {
    executeWithRetry(sql, params, maxRetries, 0, username, gameId, resultHandler);
}

private void executeWithRetry(String sql, Tuple params, int maxRetries, int attempt, String username, String gameId, Handler<AsyncResult<JsonObject>> resultHandler) {
    jdbcPool.preparedQuery(sql)
            .execute(params, ar -> {
                if (ar.succeeded()) {
                    if (ar.result().rowCount() > 0) {
                        // Récupérer l'ordre du joueur
                        String getOrderSql = "SELECT player_order FROM game_players WHERE game_id = ? AND user_id = ?";
                        
                        jdbcPool.preparedQuery(getOrderSql)
                                .execute(Tuple.of(gameId, params.getString(1)), orderAr -> {
                                    if (orderAr.succeeded() && orderAr.result().size() > 0) {
                                        int playerOrder = orderAr.result().iterator().next().getInteger("player_order");
                                        
                                        JsonObject response = new JsonObject()
                                                .put("message", username + " joined the game successfully")
                                                .put("userId", params.getString(1))
                                                .put("controllerId", params.getString(2))
                                                .put("username", username)
                                                .put("playerOrder", playerOrder)
                                                .put("status", GamePlayerStatus.NOT_READY.name())
                                                .put("gameId", gameId);
                                        
                                        log.info("Player {} successfully joined game {} with order {}", username, gameId, playerOrder);
                                        resultHandler.handle(Future.succeededFuture(response));
                                    } else {
                                        resultHandler.handle(Future.failedFuture(new RuntimeException("Failed to retrieve player order after insertion")));
                                    }
                                });
                    } else {
                        String errorMsg = username + " could not join game: " + gameId;
                        resultHandler.handle(Future.failedFuture(new RuntimeException(errorMsg)));
                    }
                } else {
                    String errorMessage = ar.cause().getMessage();
                    
                    // Retry en cas de deadlock
                    if ((errorMessage.contains("Deadlock") || errorMessage.contains("1213")) && attempt < maxRetries) {
                        log.warn("Deadlock detected, retrying... Attempt {}/{} for player {} in game {}", 
                                attempt + 1, maxRetries, username, gameId);
                        
                        // Attendre un délai aléatoire avant de réessayer (100-300ms)
                        long delay = 100 + (long)(Math.random() * 200);
                        
                        // Programmer la retry après le délai
                        vertx.setTimer(delay, timerId -> {
                            executeWithRetry(sql, params, maxRetries, attempt + 1, username, gameId, resultHandler);
                        });
                    } else {
                        log.error("Database error during join for player {} in game {}: {}", username, gameId, errorMessage);
                        
                        if (errorMessage.contains("Duplicate entry") || errorMessage.contains("PRIMARY")) {
                            String duplicateMsg = username + " is already in game: " + gameId;
                            resultHandler.handle(Future.failedFuture(new IllegalArgumentException(duplicateMsg)));
                        } else {
                            resultHandler.handle(Future.failedFuture(ar.cause()));
                        }
                    }
                }
            });
}

    public void isPlayerInGame(String gameId, String userId, Handler<AsyncResult<Boolean>> resultHandler) {
        // Prepare the SQL statement
        String sql = "SELECT * FROM game_players WHERE game_id = ? AND user_id = ?";

        // Execute select query
        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(gameId, userId), ar -> {
                    if (ar.succeeded()) {
                        resultHandler.handle(Future.succeededFuture(ar.result().size() > 0));
                    } else {
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }

    public void getNextPlayerOrder(String gameId, Handler<AsyncResult<Integer>> resultHandler) {
        // Prepare the SQL statement to get the maximum player order
        String sql = "SELECT COALESCE(MAX(player_order), 0) AS max_order FROM game_players WHERE game_id = ?";

        // Execute select query
        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(gameId), ar -> {
                    if (ar.succeeded()) {
                        try {
                            // ✅ Vérifier que le résultat n'est pas vide
                            if (ar.result().size() == 0) {
                                log.warn("No result returned for getNextPlayerOrder with gameId: {}", gameId);
                                resultHandler.handle(Future.succeededFuture(1)); // Premier joueur
                                return;
                            }

                            Row row = ar.result().iterator().next();
                            Integer maxOrder = row.getInteger("max_order");

                            // ✅ Gérer le cas où max_order est null
                            int nextOrder = (maxOrder != null ? maxOrder : 0) + 1;

                            log.debug("Next player order for game {}: {}", gameId, nextOrder);
                            resultHandler.handle(Future.succeededFuture(nextOrder));

                        } catch (Exception e) {
                            log.error("Error processing getNextPlayerOrder result for game {}: {}", gameId, e.getMessage(), e);
                            resultHandler.handle(Future.failedFuture(e));
                        }

                    } else {
                        log.error("Failed to get next player order for game {}: {}", gameId, ar.cause().getMessage());
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }

    public Future<Void> updatePlayerStatus(String playerId, GamePlayerStatus status, String gameId) {
        // Prepare the SQL statement to update player status
        String sql = "UPDATE game_players SET status = ? WHERE user_id = ? AND game_id = ?";

        // Execute update query
        return Future.future(promise -> jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(status.toString(), playerId, gameId), result -> {
                    if (result.succeeded()) {
                        promise.complete();
                    } else {
                        promise.fail(result.cause());
                    }
                }));
    }

    public Future<Void> updateGamePlayer(GamePlayerModel gamePlayer) {
        // Prepare the SQL statement to update game player
        String sql = "UPDATE game_players SET game_round = ?, total_move_time = ?, is_eliminated = ? " +
                     "WHERE user_id = ? AND game_id = ?";

        // Execute update query
        return Future.future(promise -> jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(
                        gamePlayer.getGameRound(),
                        gamePlayer.getTotalMoveTime(),
                        gamePlayer.isEliminated(),
                        gamePlayer.getUserId(),
                        gamePlayer.getGameId()
                ), ar -> {
                    if (ar.succeeded()) {
                        log.info("Successfully updated game player: {}", gamePlayer.getUserId());
                        promise.complete();
                    } else {
                        log.error("Failed to update game player: {}. Error: {}", gamePlayer.getUserId(), ar.cause().getMessage());
                        promise.fail(ar.cause());
                    }
                }));
    }

    public Future<List<GamePlayerModel>> getAllPlayers(String gameId) {
        // Prepare the SQL statement to get all players in a game
        String sql = "SELECT * FROM game_players WHERE game_id = ?";

        // Execute select query
        return Future.future(promise -> jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(gameId), ar -> {
                    if (ar.succeeded()) {
                        log.info("Successfully fetched players for game ID: {}", gameId);
                        List<GamePlayerModel> players = new ArrayList<>();
                                for (Row row : ar.result()) {
                                    players.add(GamePlayerModel.builder()
                                            .gameId(row.getString("game_id"))
                                            .userId(row.getString("user_id"))
                                            .playerOrder(row.getInteger("player_order"))
                                            .gameRound(row.getInteger("game_round"))
                                            .isEliminated(row.getBoolean("is_eliminated"))
                                            .status(GamePlayerStatus.valueOf(row.getString("status")))
                                            .build());
                                }
                        promise.complete(players);
                    } else {
                        promise.fail(ar.cause());
                    }
                }));
    }
}
