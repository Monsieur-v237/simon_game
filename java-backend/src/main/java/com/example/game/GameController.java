package com.example.game;

import com.example.gamePlayer.GamePlayerService;
import com.example.gameTurn.GameTurnRequest;
import com.example.http.ErrorHandler;
import com.example.http.HttpController;
import io.vertx.core.Vertx;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import lombok.extern.slf4j.Slf4j;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class GameController implements HttpController {

    private final GameService gameService;
    private final EventBus eventBus;
    private final ErrorHandler errorHandler = new ErrorHandler();
    private final GamePlayerService gamePlayerService;

    // Map pour tracking des requêtes en cours
    private final Set<String> processingRequests = ConcurrentHashMap.newKeySet();

    public GameController(Vertx vertx) {
        this.eventBus = vertx.eventBus();
        this.gameService = new GameService();
        this.gamePlayerService = new GamePlayerService();
    }

    @Override
    public void registerRoutes(Router router) {
        router.post("/api/games").handler(this::handleCreateGame);
        router.post("/api/games/:gameId/start").handler(this::handleStartGame);
        router.post("/api/games/:gameId/turns").handler(this::handleGameTurns);
        router.post("/api/games/addPlayer").handler(this::handleAddPlayer);
    }

    private void handleAddPlayer(RoutingContext ctx) {
        log.info("Executing handleAddPlayer in GameController");
        String username = ctx.body().asJsonObject().getString("username");
        String password = ctx.body().asJsonObject().getString("password");
        String controllerId = ctx.body().asJsonObject().getString("controllerId");

        if (username == null || password == null || controllerId == null) {
            // If username, password or controllerId is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required fields: username, password or controllerId");
            return;
        }

        // Clé plus spécifique incluant une signature temporelle
        String requestKey = username + "|" + controllerId + "|" + System.currentTimeMillis() / 1000; // Seconde actuelle

        // Vérifier si une requête identique est déjà en cours
        if (!processingRequests.add(requestKey)) {
            log.warn("Duplicate request detected for user: {} with controller: {}", username, controllerId);
            ctx.response()
                    .setStatusCode(429) // Too Many Requests
                    .end(new JsonObject().put("error", "Request already in progress").encodePrettily());
            return;
        }

        gamePlayerService.addPlayerToGame(username, password, controllerId, res -> {
            try {
                if (res.succeeded()) {
                    JsonObject response = res.result();
                    ctx.response().setStatusCode(201).end(response.encodePrettily());
                    log.debug("Player added successfully: {}", response.encodePrettily());

                    // Publish the player added event to the event bus
                    //eventBus.publish("game.player.added", response);
                    //log.info("Event published: game.player.added with data: {}", response.encodePrettily());

                } else {
                    log.error("Error adding player: {}", res.cause().getMessage());
                    // Handle the error using the ErrorHandler
                    errorHandler.handleError(res, ctx);
                }
            }finally {
                processingRequests.remove(requestKey); // Retirer la clé de la requête en cours
            }
        });
    }

    private void handleGameTurns(RoutingContext ctx) {
        String gameId = ctx.request().getParam("gameId");
        if (gameId == null) {
            // If gameId is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing parameter: gameId");
            return;
        }

        String playerId = ctx.body().asJsonObject().getString("playerId");
        int moveTime = ctx.body().asJsonObject().getInteger("moveTime");

        String[] generatedSequence = ctx.body().asJsonObject().getJsonArray("generatedSequence")
                .stream()
                .map(Object::toString)
                .toArray(String[]::new);

        String[] playedSequence = ctx.body().asJsonObject().getJsonArray("playedSequence")
                .stream()
                .map(Object::toString)
                .toArray(String[]::new);

        if (playerId == null || generatedSequence.length < 1 || playedSequence.length < 1 || moveTime < 1) {
            // If playerId or sequences are null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required fields: playerId, moveTime, generatedSequence or playedSequence");
            return;
        }

        GameTurnRequest turnRequest = GameTurnRequest.builder()
                .playerId(playerId)
                .generatedSequence(generatedSequence)
                .playedSequence(playedSequence)
                .moveTime(moveTime)
                .build();

        this.gameService.handleGameTurn(gameId, turnRequest, res -> {
            if (res.succeeded()) {
                JsonObject response = res.result();
                JsonObject nextColorSequence = response.getJsonObject("nextColorSequence");
                JsonObject scores = new JsonObject();
                scores.put("scores", response.getJsonArray("scores"));
                boolean isPlayerEliminated = response.getBoolean("isPlayerEliminated");
                boolean isGameOver = response.getBoolean("isGameOver");

                // publish updated scores to the event bus
                scores.put("gameId", gameId);
                eventBus.publish("game.scores.updated", scores);
                log.info("Event published: game.scores.updated with data: {}", scores.encodePrettily());

                // publish player elimination status to the event bus
                if (isPlayerEliminated) {
                    JsonObject eliminationData = new JsonObject()
                            .put("gameId", gameId)
                            .put("playerId", turnRequest.getPlayerId())
                            .put("isPlayerEliminated", true);
                    eventBus.publish("game.player.eliminated", eliminationData);
                    log.info("Event published: game.player.eliminated with data: {}", eliminationData.encodePrettily());
                }

                if (!isGameOver) {
                    // publish the next color sequence to the event bus
                    nextColorSequence.put("gameId", gameId);
                    eventBus.publish("game.color.sequence", nextColorSequence);
                    log.info("Event published: game.color.sequence with data: {}", nextColorSequence.encodePrettily());

                } else {
                    // If the game is over, publish a game over event
                    JsonObject gameOverData = new JsonObject()
                            .put("gameId", gameId)
                            .put("isGameOver", true);
                    eventBus.publish("game.over", gameOverData);
                    log.info("Event published: game.over with data: {}", gameOverData.encodePrettily());
                }

                ctx.response().setStatusCode(200).end(response.encodePrettily());

            } else {
                log.error("Error processing game turn: {}", res.cause().getMessage());
                // Handle the error using the ErrorHandler
                errorHandler.handleError(res, ctx);
            }
        });

    }

    private void handleStartGame(RoutingContext ctx) {
        String gameId = ctx.pathParam("gameId");
        if (gameId == null) {
            // If gameId is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing parameter: gameId");
            return;
        }

        gameService.startGame(gameId, res -> {
            if (res.succeeded()) {
                JsonObject response = res.result();
                //ctx.response().setStatusCode(200).end(response.encodePrettily());
                log.debug("Game started successfully with ID: {}", response.getString("gameId"));

                // Publish the started object to the event bus
                eventBus.publish("game.start", response);

                log.info("Event published: game.started with ID: {}", response.getString("gameId"));

                // Generate the first color sequence
                this.gamePlayerService.getNextPlayer(gameId)
                        .onSuccess(nextPlayer -> {
                            // Generate the next color sequence
                            JsonObject colorSequence = gameService.generateNextColorSequence(nextPlayer.getGameRound(), nextPlayer.getUserId());
                            log.info("Generated color sequence: {}", colorSequence.encodePrettily());

                            // Prepare the response
                            JsonObject firstSequence = colorSequence
                                    .put("gameId", gameId);
                            // Publish the first color sequence to the event bus
                            eventBus.publish("game.color.sequence", firstSequence);
                            log.info("Event published: game.color.sequence with data: {}", firstSequence.encodePrettily());
                        })
                        .onFailure(err -> log.error("Failed to get next player: {}", err.getMessage()));

                ctx.response().setStatusCode(200).end(response.encodePrettily());

            } else {
                log.error("Error starting game: {}", res.cause().getMessage());
                // Handle the error using the ErrorHandler
                errorHandler.handleError(res, ctx);
            }
        });
    }

    private void handleCreateGame(RoutingContext ctx) {
        String type = ctx.body().asJsonObject().getString("type");
        String hostId = ctx.body().asJsonObject().getString("hostId");
        if (hostId == null || type == null) {

            // If hostId or type is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required fields: hostId or type");
            return;
        }
        if (GameType.stringToType(type) == null) {

            // If type is not valid, return a 400 error
            errorHandler.handleError(400, ctx, "Invalid game type");
            return;
        }

        GameRequest gameRequest = ctx.body().asJsonObject().mapTo(GameRequest.class);

        log.info("ctx.body().asJsonObject(): {} : {}", gameRequest.hostId(), gameRequest.type());

        gameService.createGame(gameRequest, res -> {
            if (res.succeeded()) {
                JsonObject response = res.result();

                ctx.response().setStatusCode(201).end(response.encodePrettily());
                log.debug("Game created successfully with ID: {}", response.getString("gameId"));

                // Publish the created object to the event bus
                eventBus.publish("game.created", response);

                log.info("Event published: game.created with ID: {}", response.getString("gameId"));

            } else {
                log.error("Error creating game: {}", res.cause().getMessage());
                // Handle the error using the ErrorHandler
                errorHandler.handleError(res, ctx);
            }
        });

    }
}
