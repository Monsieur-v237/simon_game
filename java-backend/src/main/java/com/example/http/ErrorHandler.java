package com.example.http;

import io.vertx.core.AsyncResult;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.RoutingContext;
import lombok.extern.slf4j.Slf4j;

import java.util.NoSuchElementException;

/**
 * ErrorHandler class to handle different types of errors in the application.
 * It provides methods to handle errors based on the type of exception or status code.
 */
@Slf4j
public class ErrorHandler {


    // Handle errors based on the type of exception
    public void handleError(AsyncResult<JsonObject> res, RoutingContext ctx) {
        int statusCode = 500; // Default status code for internal server error
        JsonObject response = new JsonObject().put("errorMsg", res.cause().getMessage());

        if (res.cause() instanceof NoSuchElementException) {
            statusCode = 404;

        } else if (res.cause() instanceof IllegalArgumentException) {
            statusCode = 400;

        } else if (res.cause() instanceof RuntimeException) {
            statusCode = 409; // Conflict status code for runtime exceptions

        } else {
            response = new JsonObject().put("errorMsg", "Internal server error");
        }

        ctx.response()
                .setStatusCode(statusCode)
                .end(response.encodePrettily());
        log.error("Error response: statusCode={}, message={}", statusCode, res.cause().getMessage());
    }

    // Handle errors based on the status code and message
    public void handleError(int statusCode, RoutingContext ctx, String message) {
        ctx.response()
                .setStatusCode(statusCode)
                .end(new JsonObject().put("errorMsg", message).encodePrettily());
        log.error("Error response: statusCode={}, message={}", statusCode, message);
    }
}
