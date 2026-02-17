package com.example.user;

import com.example.database.DatabaseClient;
import io.vertx.core.AsyncResult;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.Tuple;
import lombok.extern.slf4j.Slf4j;

import java.util.NoSuchElementException;
import java.util.UUID;

@Slf4j
public class UserRepository {

    // Database connection pool
    private final JDBCPool jdbcPool;

    public UserRepository() {
        this.jdbcPool = DatabaseClient.getInstance();
    }

    public void getUserById(String userId, Handler<AsyncResult<JsonObject>> resultHandler) {
        // Prepare the SQL statement
        String sql = "SELECT id,username,email FROM users WHERE id = ?";

        // Execute select query
        jdbcPool.preparedQuery(sql)
                .execute(Tuple.of(userId), ar -> {
                    if (ar.succeeded()) {
                        // Check if the result set is empty
                        if (ar.result().size() == 0) {
                            resultHandler.handle(Future.failedFuture(new NoSuchElementException("User not found with id: " + userId)));
                            return;
                        }
                        JsonObject user = ar.result().iterator().next().toJson();
                        resultHandler.handle(Future.succeededFuture(user));

                    } else {
                         resultHandler.handle(Future.failedFuture(ar.cause()));
                    }
                });
    }

    public void insertUser(String username, String email, String password, Handler<AsyncResult<Void>> resultHandler) {
        String sql = "INSERT INTO users (id, username, email, password, created_at, updated_at) VALUES (?, ?, ?, ?, NOW(), NOW())";
        String generatedId = UUID.randomUUID().toString();

        jdbcPool
                .preparedQuery(sql)
                .execute(Tuple.of(generatedId, username, email, password))
                .onSuccess(rows -> resultHandler.handle(Future.succeededFuture()))
                .onFailure(err -> resultHandler.handle(Future.failedFuture(err)));
    }

    public void getUserByUsernameOrEmail(String identifier, Handler<AsyncResult<JsonObject>> resultHandler) {
        String sql = "SELECT id, username, email, password FROM users WHERE username = ? OR email = ? LIMIT 1";
        jdbcPool
                .preparedQuery(sql)
                .execute(Tuple.of(identifier, identifier))
                .onSuccess(rows -> {
                    if (rows.size() == 0) {
                        resultHandler.handle(Future.failedFuture(new NoSuchElementException("User not found")));
                        return;
                    }
                    JsonObject user = rows.iterator().next().toJson();
                    log.info("User found: {}", user.encodePrettily());
                    resultHandler.handle(Future.succeededFuture(user));
                })
                .onFailure(err -> resultHandler.handle(Future.failedFuture(err)));
    }

}
