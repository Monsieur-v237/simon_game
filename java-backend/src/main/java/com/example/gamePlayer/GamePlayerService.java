package com.example.gamePlayer;

import com.example.auth.AuthService;
import com.example.game.GameRepository;
import com.example.game.GameRequest;
import com.example.game.GameStatus;
import com.example.game.GameType;
import com.example.gameTurn.GameTurnModel;
import com.example.gameTurn.GameTurnRepository;
import com.example.user.UserRepository;
import io.vertx.core.AsyncResult;
import io.vertx.core.CompositeFuture;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.json.JsonObject;
import lombok.extern.slf4j.Slf4j;

import java.util.Comparator;
import java.util.NoSuchElementException;

@Slf4j
public class GamePlayerService {

    private final GamePlayerRepository gamePlayerRepository;
    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final GameTurnRepository gameTurnRepository;
    private final AuthService authService;

    public GamePlayerService() {
        this.gamePlayerRepository = new GamePlayerRepository();
        this.gameRepository = new GameRepository();
        this.userRepository = new UserRepository();
        this.gameTurnRepository = new GameTurnRepository();
        this.authService = new AuthService();
    }

    public void joinGame(String userId, String controllerId, int inviteCode, Handler<AsyncResult<JsonObject>> resultHandler) {

        Future<JsonObject> gameFuture = Future.future(promise -> gameRepository.getGameByInviteCode(inviteCode, promise));
        Future<JsonObject> userFuture = Future.future(promise -> userRepository.getUserById(userId, promise));

        CompositeFuture.all(gameFuture, userFuture)
                .compose(composite -> {
                    JsonObject game = composite.resultAt(0);
                    JsonObject user = composite.resultAt(1);

                    if (game == null) {
                        return Future.failedFuture(new NoSuchElementException(gameFuture.cause().getMessage()));
                    }

                    if (user == null) {
                        return Future.failedFuture(new NoSuchElementException("User not found with id: " + userId));
                    }

                    if (!game.getString("status").equals("PENDING")) {
                        return Future.failedFuture(new RuntimeException("Game is already in progress or finished"));
                    }

                    log.info("Game found: {}", game.encodePrettily());
                    log.info("User found: {}", user.encodePrettily());

                    String gameId = game.getString("id");
                    log.info("Game Id: {}", gameId);
                    String username = user.getString("username");
                    log.info("Username: {}", username);

                    log.info("User {} is attempting to join game: {}", username, gameId);
                    return Future.<JsonObject>future(promise -> gamePlayerRepository.joinGame(gameId, userId, controllerId, username, promise));

                }).onComplete(resultHandler);

    }

    public Future<Void> updatePlayerStatus(String playerId, GamePlayerStatus status, String gameId) {
        return Future.future(promise -> gameRepository.getGameById(gameId, res -> {
            if (res.succeeded()) {
                JsonObject game = res.result();
                String gameStatus = game.getString("status");

                if (gameStatus != null && (gameStatus.equals("IN_PROGRESS") || gameStatus.equals("FINISHED"))) {
                    promise.fail(new IllegalArgumentException("Game is already in progress or finished"));
                    return;
                }

                // Get user by playerId and then update player status
                Future.<JsonObject>future(userPromise -> userRepository.getUserById(playerId, userPromise))
                    .compose(user -> gamePlayerRepository.updatePlayerStatus(playerId, status, gameId))
                    .onSuccess(result -> promise.complete())
                    .onFailure(promise::fail);

            } else {
                promise.fail(new NoSuchElementException("Game not found with id: " + gameId));
            }
        }));
    }

    public Future<GamePlayerModel> getNextPlayer(String gameId) {
        log.info("Getting next player for game: {}", gameId);
        
        return gamePlayerRepository.getAllPlayers(gameId)
            .compose(players -> {
                if (players == null || players.isEmpty()) {
                    return Future.failedFuture(new NoSuchElementException("No players found for game: " + gameId));
                }
                
                log.info("Found {} players for game {}", players.size(), gameId);
                
                // Log player details for debugging
                for (GamePlayerModel player : players) {
                    log.info("Player: userId={}, playerOrder={}, isEliminated={}, status={}", 
                        player.getUserId(), player.getPlayerOrder(), player.isEliminated(), player.getStatus());
                }

                return gameTurnRepository.getLastTurn(gameId)
                    .compose(optionalLastTurn -> {
                        log.info("Last turn retrieved: {}", optionalLastTurn.isPresent() ? optionalLastTurn.get().toString() : "None");
                        GameTurnModel lastTurn = optionalLastTurn.orElse(null);
                        log.info("Last turn found: {}", lastTurn != null ? lastTurn.toString() : "None");
                        GamePlayerModel nextPlayer;
                        
                        if (lastTurn == null) {
                            // First turn - get player with order 1
                            log.info("No previous turns found, selecting first player");
                            nextPlayer = players.stream()
                                .filter(player -> player.getPlayerOrder() == 1)
                                .findFirst()
                                .orElse(null);
                            
                            if (nextPlayer == null) {
                                // Fallback: get player with lowest order
                                nextPlayer = players.stream()
                                    .filter(player -> !player.isEliminated())
                                    .min(Comparator.comparingInt(GamePlayerModel::getPlayerOrder))
                                    .orElse(null);
                            }
                        } else {
                            // Find next player based on previous turn
                            String previousPlayerId = lastTurn.getPlayerId();
                            log.info("Previous player: {}", previousPlayerId);
                            
                            int previousPlayerOrder = players.stream()
                                .filter(player -> player.getUserId().equals(previousPlayerId))
                                .findFirst()
                                .map(GamePlayerModel::getPlayerOrder)
                                .orElse(-1);
                            
                            log.info("Previous player order: {}", previousPlayerOrder);

                            // Find next non-eliminated player with higher order
                            nextPlayer = players.stream()
                                .filter(player -> !player.isEliminated())
                                .filter(player -> player.getPlayerOrder() > previousPlayerOrder)
                                .min(Comparator.comparingInt(GamePlayerModel::getPlayerOrder))
                                .orElse(null);

                            // If no player found, wrap around to first non-eliminated player
                            if (nextPlayer == null) {
                                nextPlayer = players.stream()
                                    .filter(player -> !player.isEliminated())
                                    .min(Comparator.comparingInt(GamePlayerModel::getPlayerOrder))
                                    .orElse(null);
                            }
                        }

                        if (nextPlayer != null) {
                            log.info("Next player selected: userId={}, playerOrder={}",
                                    nextPlayer.getUserId(), nextPlayer.getPlayerOrder());
                        } else {
                            log.warn("No next player could be determined for game: {}", gameId);
                        }

                        return Future.succeededFuture(nextPlayer);
                    });
            });
    }

    public void addPlayerToGame(String username, String password, String controllerId, Handler<AsyncResult<JsonObject>> resultHandler) {
        log.info("Enter in addPlayerToGame in GamePlayerService");
        // Login the user
        authService.login(username, password, loginResult -> {
            log.info("Executing login for user: {}", username);
            if (loginResult.failed()) {
                log.error("Login failed for user {}: {}", username, loginResult.cause().getMessage());
                resultHandler.handle(Future.failedFuture(loginResult.cause()));
                return;
            }

            JsonObject tokens = loginResult.result();
            String userId = tokens.getString("userId");
            // We check if a game is PENDING
            gameRepository.findGameByStatus(GameStatus.PENDING, gameRes -> {
                log.info("Exuting findGameByStatus for user: {}", username);
                if (gameRes.failed()) {
                    log.error("Failed to find a pending game: {}", gameRes.cause().getMessage());
                    resultHandler.handle(Future.failedFuture(gameRes.cause()));
                    return;
                }

                JsonObject game = gameRes.result();
                if (game == null || game.isEmpty()) {
                    log.info("No pending games found, creating a new game for user: {}", username);
                    // Create a new game if no pending games are found
                    GameRequest gameRequest = new GameRequest(userId, GameType.MULTIPLAYER);
                    gameRepository.createGame(gameRequest, createGameRes -> {
                        log.info("Creating a new game for user: {}", username);
                        if (createGameRes.failed()) {
                            log.error("Failed to create a new game: {}", createGameRes.cause().getMessage());
                            resultHandler.handle(Future.failedFuture(createGameRes.cause()));

                        } else {
                            JsonObject newGame = createGameRes.result();
                            log.info("New game created successfully: {}", newGame.encodePrettily());

                            // Join the existing pending game
                            joinGame(userId, controllerId, newGame.getInteger("inviteCode"), joinResult -> {
                                log.info("Joining after create game for user: {}", username);
                                if (joinResult.failed()) {
                                    log.error("Failed to join existing game: {}", joinResult.cause().getMessage());
                                    resultHandler.handle(Future.failedFuture(joinResult.cause()));
                                } else {
                                    // Successfully joined the game
                                    JsonObject joinedGame = joinResult.result();
                                    joinedGame.forEach(joinedGameDetail -> tokens.put(joinedGameDetail.getKey(), joinedGameDetail.getValue()));
                                    log.info("Successfully joined existing game: {}", joinedGame.encodePrettily());
                                    resultHandler.handle(Future.succeededFuture(tokens));
                                }
                            });
                        }
                    });

                } else {
                    // Join the existing pending game
                    log.info("Found existing pending game: {}", game.encodePrettily());
                    joinGame(userId, controllerId, game.getInteger("inviteCode"), joinResult -> {
                        log.info("Joining existing pending game for user: {}", username);
                        if (joinResult.failed()) {
                            log.error("Failed to join existing game: {}", joinResult.cause().getMessage());
                            resultHandler.handle(Future.failedFuture(joinResult.cause()));
                        } else {
                            // Successfully joined the game
                            JsonObject joinedGame = joinResult.result();
                            joinedGame.forEach(joinedGameDetail -> tokens.put(joinedGameDetail.getKey(), joinedGameDetail.getValue()));
                            log.info("Successfully joined existing game: {}", joinedGame.encodePrettily());
                            resultHandler.handle(Future.succeededFuture(tokens));
                        }
                    });
                }
            });

        });
    }
}