package com.example.gamePlayer;

import com.example.http.ErrorHandler;
import com.example.http.HttpController;
import io.vertx.core.AsyncResult;
import io.vertx.core.Vertx;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import lombok.extern.slf4j.Slf4j;

import java.util.NoSuchElementException;

@Slf4j
public class GamePlayerController implements HttpController {

    private final GamePlayerService gamePlayerService;
    private final EventBus eventBus;
    private final ErrorHandler errorHandler = new ErrorHandler();

    public GamePlayerController(Vertx vertx) {
        this.eventBus = vertx.eventBus();
        this.gamePlayerService = new GamePlayerService();
    }

    @Override
    public void registerRoutes(Router router) {
        router.post("/api/games/join").handler(this::handleJoinGame);
        router.post("/api/players/:playerId/updateStatus").handler(this::handleUpdatePlayerStatus);
    }

    private void handleUpdatePlayerStatus(RoutingContext ctx) {
        // Extract playerId from the path parameter
        String playerId = ctx.pathParam("playerId");
        // Extract status from the request body
        String status = ctx.body().asJsonObject().getString("status");
        String gameId = ctx.body().asJsonObject().getString("gameId");

        if (playerId == null || status == null || gameId == null) {
            // If playerId or status or gameId is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required fields: playerId or status or gameId");
            return;
        }

        // Get the player status from the string
        GamePlayerStatus playerStatus;
        try {
            playerStatus = GamePlayerStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            // If the status is not valid, return a 400 error
            errorHandler.handleError(400, ctx, "Invalid player status: " + status);
            return;
        }

        this.gamePlayerService.updatePlayerStatus(playerId, playerStatus, gameId)
        .onSuccess(res -> {

            JsonObject response = new JsonObject().put("message", "Player status updated successfully");
            ctx.response().setStatusCode(200).end(response.encode());
            log.debug("Player {} status updated to {}", playerId, playerStatus);

            // Publish the updated player status to the event bus
            JsonObject playerStatusUpdate = new JsonObject()
                    .put("playerId", playerId)
                    .put("status", playerStatus.toString())
                    .put("gameId", gameId);
            eventBus.publish("player.status", playerStatusUpdate);

        }).onFailure(err -> {
            log.error("Error updating player status for playerId {}: {}", playerId, err.getMessage());
            switch (err){
                // If the player is not found, return a 404 error
                case NoSuchElementException e -> errorHandler.handleError(404, ctx, e.getMessage());
                // If the status is invalid, return a 400 error
                case IllegalArgumentException e -> errorHandler.handleError(400, ctx, e.getMessage());
                // For any other error, return a 500 error
                default -> errorHandler.handleError(500, ctx, "Error updating player status");
            }
        });

    }

    public void handleJoinGame(RoutingContext ctx) {

        // We need to get the userId and inviteCode from the body
        String userId = ctx.body().asJsonObject().getString("userId");
        String inviteCode = ctx.body().asJsonObject().getString("inviteCode");

        if (userId == null || inviteCode == null) {

            // If userId or inviteCode is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required fields: userId or inviteCode");
            return;
        }

        // Validate the inviteCode format (number with 6 digits)
        if (!inviteCode.matches("^[0-9]{6}$")) {

            // If inviteCode is not valid, return a 400 error
            errorHandler.handleError(400, ctx, "Invalid invite code");
            return;
        }

        int inviteCodeInt = Integer.parseInt(inviteCode);

        gamePlayerService.joinGame(userId, "Web-controller", inviteCodeInt, res -> {
            if (res.succeeded()) {
                ctx.response().setStatusCode(200).end(res.result().encodePrettily());
                log.debug("Player {} joined game {}", userId, res.result().getString("gameId"));

                // Publish the joined object to the event bus
                eventBus.publish("game.join", res.result());

            } else {
                log.error("Error joining game with invite code: {}", inviteCode, res.cause());
                // Handle the error using the ErrorHandler
                errorHandler.handleError(res, ctx);
            }
        });
    }


}