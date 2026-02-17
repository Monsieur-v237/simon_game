package com.example.auth;

import com.example.user.UserRepository;
import io.vertx.core.AsyncResult;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.auth.JWTOptions;
import io.vertx.ext.auth.jwt.JWTAuth;
import io.vertx.ext.auth.jwt.JWTAuthOptions;
import io.vertx.ext.auth.PubSecKeyOptions;
import lombok.extern.slf4j.Slf4j;
import org.mindrot.jbcrypt.BCrypt;

import java.util.NoSuchElementException;
import java.util.Objects;

@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final JWTAuth jwtAuth;

    public AuthService(Vertx vertx, String jwtSecret) {
        this.userRepository = new UserRepository();
        JWTAuthOptions options = new JWTAuthOptions()
                .addPubSecKey(new PubSecKeyOptions()
                        .setAlgorithm("HS256")
                        .setBuffer(Objects.requireNonNullElse(jwtSecret, "change-me-super-secret")));
        this.jwtAuth = JWTAuth.create(vertx, options);
    }

    public AuthService() {
        this.userRepository = new UserRepository();
        String jwtSecret = System.getenv("JWT_SECRET");
        Vertx vertx = Vertx.currentContext() != null ? Vertx.currentContext().owner() : Vertx.vertx();

        JWTAuthOptions options = new JWTAuthOptions()
                .addPubSecKey(new PubSecKeyOptions()
                        .setAlgorithm("HS256")
                        .setBuffer(Objects.requireNonNullElse(jwtSecret, "change-me-super-secret")));
        this.jwtAuth = JWTAuth.create(vertx, options);
    }


    public void register(String username, String email, String password, Handler<AsyncResult<JsonObject>> resultHandler) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            resultHandler.handle(Future.failedFuture("Invalid username or password"));
            return;
        }

        String hashed = BCrypt.hashpw(password, BCrypt.gensalt(12));

        // Will fail with SQL constraint if duplicate username/email exists
        userRepository.insertUser(username, email, hashed, ar -> {
            if (ar.succeeded()) {
                resultHandler.handle(Future.succeededFuture(new JsonObject().put("status", "registered")));
            } else {
                resultHandler.handle(Future.failedFuture(ar.cause()));
            }
        });
    }

    public void login(String identifier, String password, Handler<AsyncResult<JsonObject>> resultHandler) {
        if (identifier == null || password == null) {
            resultHandler.handle(Future.failedFuture(new IllegalArgumentException("Invalid identifier or password")));
            return;
        }

        // TEMPORARY: Test mode without database
        if ("test".equals(identifier) && "test".equals(password)) {
            String userId = "test-user-id";
            String username = "test";

            String accessToken = jwtAuth.generateToken(
                    new JsonObject().put("sub", userId).put("username", username),
                    new JWTOptions().setAlgorithm("HS256").setExpiresInMinutes(15)
            );

            String refreshToken = jwtAuth.generateToken(
                    new JsonObject().put("sub", userId).put("type", "refresh"),
                    new JWTOptions().setAlgorithm("HS256").setExpiresInMinutes(60 * 24 * 7) // 7 days
            );

            JsonObject tokens = new JsonObject()
                    .put("accessToken", accessToken)
                    .put("refreshToken", refreshToken)
                    .put("userId", userId)
                    .put("username", username);

            resultHandler.handle(Future.succeededFuture(tokens));
            return;
        }

        // Original database logic (commented out for now)
        userRepository.getUserByUsernameOrEmail(identifier, ar -> {
            if (ar.failed()) {
                log.error("User not found: ", ar.cause());
                resultHandler.handle(Future.failedFuture(new NoSuchElementException("User not found")));
                return;
            }

            JsonObject user = ar.result();
            String userId = user.getString("id");
            String username = user.getString("username");
            String passwordHash = user.getString("password");

            if (passwordHash == null || !BCrypt.checkpw(password, passwordHash)) {
                log.error("Invalid password for user: {}", username);
                resultHandler.handle(Future.failedFuture(new IllegalArgumentException("Invalid identifier or password")));
                return;
            }

            String accessToken = jwtAuth.generateToken(
                    new JsonObject().put("sub", userId).put("username", username),
                    new JWTOptions().setAlgorithm("HS256").setExpiresInMinutes(15)
            );

            String refreshToken = jwtAuth.generateToken(
                    new JsonObject().put("sub", userId).put("type", "refresh"),
                    new JWTOptions().setAlgorithm("HS256").setExpiresInMinutes(60 * 24 * 7) // 7 days
            );

            JsonObject tokens = new JsonObject()
                    .put("accessToken", accessToken)
                    .put("refreshToken", refreshToken)
                    .put("userId", userId)
                    .put("username", username);

            log.info("User {} logged in successfully", username);
            log.info("Generated tokens: {}", tokens.encodePrettily());
            resultHandler.handle(Future.succeededFuture(tokens));
        });
        
        // For now, reject all other credentials
        //resultHandler.handle(Future.failedFuture("Invalid credentials"));
    }

    public void refresh(String refreshToken, Handler<AsyncResult<JsonObject>> resultHandler) {
        if (refreshToken == null || refreshToken.isBlank()) {
            resultHandler.handle(Future.failedFuture(new IllegalArgumentException("Invalid refresh token")));
            return;
        }

        jwtAuth.authenticate(new JsonObject().put("token", refreshToken), authn -> {
            if (authn.failed()) {
                resultHandler.handle(Future.failedFuture(new IllegalArgumentException("Invalid refresh token")));
                return;
            }
            String userId = authn.result().principal().getString("sub");

            String newAccess = jwtAuth.generateToken(
                    new JsonObject().put("sub", userId),
                    new JWTOptions().setAlgorithm("HS256").setExpiresInMinutes(15)
            );
            resultHandler.handle(Future.succeededFuture(new JsonObject().put("accessToken", newAccess)));
        });
    }
}


