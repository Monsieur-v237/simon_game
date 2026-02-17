package com.example.game;

import com.example.database.DatabaseClient;
import io.vertx.core.AsyncResult;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.Tuple;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import java.util.UUID;


public class GameRepository {

    // Database connection pool
    private final JDBCPool jdbcPool;

    public GameRepository() {
        this.jdbcPool = DatabaseClient.getInstance();
    }

    // Method to create a new game
    public void createGame(GameRequest gameRequest, Handler<AsyncResult<JsonObject>> resultHandler) {
        JsonObject response = new JsonObject();

        // Prepare the object GameModel
        GameModel gameModel = GameModel.builder()
                .id(UUID.randomUUID().toString())
                .hostId(gameRequest.hostId())
                .inviteCode(gameRequest.type() == GameType.MULTIPLAYER ? generateRandomCode() : 0)
                .type(gameRequest.type())
                .status(GameStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        // Prepare the SQL statement
        String sql = "INSERT INTO games (id, host_id, invite_code, type, status, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        // Execute insert query
        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(
                        gameModel.getId(),
                        gameModel.getHostId(),
                        gameModel.getInviteCode(),
                        gameModel.getType().name(), // Convert enum to String
                        gameModel.getStatus().name(),
                        gameModel.getCreatedAt()
                ), ar -> {
                    if (ar.succeeded()) {
                        response.put("message", "Game created successfully");
                        response.put("gameId", gameModel.getId());
                        if (gameRequest.type() == GameType.MULTIPLAYER) {
                            response.put("inviteCode", gameModel.getInviteCode());
                        }

                        resultHandler.handle(Future.succeededFuture(response));
                    } else {
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }

    // Find game by status
    public void findGameByStatus(GameStatus status, Handler<AsyncResult<JsonObject>> resultHandler) {
        String sql = "SELECT * FROM games WHERE status = ? LIMIT 1";
        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(status.name()), ar -> {
                    if (ar.succeeded()) {
                        JsonObject response = new JsonObject();
                        if (ar.result().size() > 0) {
                            JsonObject game = ar.result().iterator().next().toJson();
                            response.put("gameId", game.getString("id"));
                            response.put("type", game.getString("type"));
                            response.put("status", game.getString("status"));
                            response.put("inviteCode", game.getInteger("invite_code"));
                            resultHandler.handle(Future.succeededFuture(response));
                        }
                        resultHandler.handle(Future.succeededFuture(response));
                    } else {
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }


    // Method to get a game by its ID
    public void getGameById(String gameId, Handler<AsyncResult<JsonObject>> resultHandler) {
        String sql = "SELECT id, host_id, invite_code, type, status FROM games WHERE id = ?";

        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(gameId), ar -> {
                    if (ar.succeeded()) {
                        if (ar.result().size() > 0) {
                            JsonObject game = ar.result().iterator().next().toJson();
                            resultHandler.handle(Future.succeededFuture(game));
                        } else {
                            resultHandler.handle(Future.failedFuture(new NoSuchElementException("Game not found with id: " + gameId)));
                        }
                    } else {
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }

    // Method to get a game by its invite code
    public void getGameByInviteCode(int inviteCode, Handler<AsyncResult<JsonObject>> resultHandler) {
        String sql = "SELECT id, host_id, invite_code, type, status FROM games WHERE invite_code = ?";

        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(inviteCode), ar -> {
                    if (ar.succeeded()) {
                        if (ar.result().size() > 0) {
                            JsonObject game = ar.result().iterator().next().toJson();
                            resultHandler.handle(Future.succeededFuture(game));
                        } else {
                            resultHandler.handle(Future.failedFuture(new NoSuchElementException("No game found with invite code: " + inviteCode)));
                        }
                    } else {
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }

    // Implement the method to generate a random code with 6 digits
    public  int generateRandomCode() {
        return (int) (Math.random() * 900000) + 100000; // Generates a random number between 100000 and 999999
    }

    public void updateGameStatus(String gameId, GameStatus gameStatus, Handler<AsyncResult<JsonObject>> resultHandler) {
        // Prepare the SQL statement
        //String sql = "UPDATE games SET status = ? WHERE id = ?";
        String sql;
        if (gameStatus == GameStatus.IN_PROGRESS) {
            sql = "UPDATE games SET status = ?, started_at = NOW() WHERE id = ?";
        } else if (gameStatus == GameStatus.FINISHED) {
            sql = "UPDATE games SET status = ?, ended_at = NOW() WHERE id = ?";
        } else {
            sql = "UPDATE games SET status = ? WHERE id = ?";
        }

        // Execute update query
        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(gameStatus.name(), gameId), ar -> {
                    if (ar.succeeded()) {
                        JsonObject response = new JsonObject();
                        if (gameStatus.name().equals(GameStatus.IN_PROGRESS.name())) {
                            response.put("message", "Game started successfully");
                        } else if (gameStatus.name().equals(GameStatus.FINISHED.name())) {
                            response.put("message", "Game finished successfully");
                        }
                        response.put("gameId", gameId);
                        response.put("status", gameStatus.name());
                        resultHandler.handle(Future.succeededFuture(response));
                    } else {
                        resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }
}
