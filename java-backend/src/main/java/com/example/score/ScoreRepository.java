package com.example.score;

import com.example.database.DatabaseClient;
import io.vertx.core.Future;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.Tuple;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public class ScoreRepository {

    // Database connection pool
    private final JDBCPool jdbcPool;

    public ScoreRepository() {
        this.jdbcPool = DatabaseClient.getInstance();
    }


    // Method to save a score
    public Future<Void> updatePlayerScore(ScoreModel score) {
        log.debug("Updating score for player: {}", score.getPlayerId());

        // Prepare the SQL statement
        String sql = "INSERT INTO scores (id, game_id, player_id, round, total_move_time, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE round = VALUES(round), total_move_time = VALUES(total_move_time), created_at = VALUES(created_at)";

        // Execute the insert or update query
        return Future.future(promise -> jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(score.getId(), score.getGameId(), score.getPlayerId(), score.getRound(), score.getTotalMoveTime(), score.getCreatedAt()), ar -> {
                    if (ar.succeeded()) {
                        log.info("Score updated successfully for player: {}", score.getPlayerId());
                        promise.complete();
                    } else {
                        log.error("Failed to update score for player: {}. Error: {}", score.getPlayerId(), ar.cause().getMessage());
                        promise.fail(ar.cause());
                    }
                }));
    }

    // Method to get the score of all players
    public Future<List<ScoreModel>> getAllPlayerScores(String gameId) {
        log.debug("Getting scores for game: {}", gameId);

        // Prepare the SQL statement
        //String sql = "SELECT * FROM scores WHERE game_id = ?";
        String sql = "SELECT * FROM scores s1 " +
                "INNER JOIN (" +
                "SELECT player_id, MAX(created_at) as latest_score_time " +
                "FROM scores WHERE game_id = ? " +
                "GROUP BY player_id " +
                ") s2 ON s1.player_id = s2.player_id AND s1.created_at = s2.latest_score_time;";

        // Execute the select query
        return Future.future(promise -> jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(gameId), ar -> {
                    if (ar.succeeded()) {
                        log.info("Scores retrieved successfully for game: {}", gameId);
                        List<ScoreModel> scores = new ArrayList<>();
                        for (Row row : ar.result()) {
                            ScoreModel score = ScoreModel.builder()
                                    .gameId(row.getString("game_id"))
                                    .playerId(row.getString("player_id"))
                                    .round(row.getInteger("round"))
                                    .totalMoveTime(row.getInteger("total_move_time"))
                                    .build();
                            scores.add(score);
                        }
                        promise.complete(scores);
                    } else {
                        log.error("Failed to retrieve scores for game: {}. Error: {}", gameId, ar.cause().getMessage());
                        promise.fail(ar.cause());
                    }
                }));
    }

}
