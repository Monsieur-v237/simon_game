package com.example.user;

import com.example.http.ErrorHandler;
import com.example.http.HttpController;
import io.vertx.core.Vertx;
import io.vertx.core.eventbus.EventBus;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static io.vertx.sqlclient.impl.SocketConnectionBase.logger;

public class UserController implements HttpController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);
    private final UserService userService;
    private final EventBus eventBus;
    private final ErrorHandler errorHandler = new ErrorHandler();

    public UserController(Vertx vertx) {
        this.eventBus = vertx.eventBus();
        this.userService = new UserService();
    }

    @Override
    public void registerRoutes(Router router) {
        router.route("/api/users*").handler(BodyHandler.create());
        router.get("/api/users/:id").handler(this::handleGetUserById);
        router.post("/api/users").handler(this::handleCreateUser);
    }

    private void handleGetUserById(RoutingContext ctx) {
        String userId = ctx.pathParam("id");
        if (userId == null) {

            // If userId is null, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required field: userId");
            return;
        }

        userService.getUserById(userId, res -> {
            if (res.succeeded()) {
                JsonObject response = res.result();
                ctx.response().setStatusCode(200).end(response.encodePrettily());
                log.info("User retrieved successfully with ID: {}", response.getString("id"));

            } else {
                log.error("Error retrieving user with Id: {}", userId, res.cause());
                // Handle the error using the ErrorHandler
                errorHandler.handleError(res, ctx);

            }
        });
    }
    private void handleCreateUser(RoutingContext ctx) {
        JsonObject body = ctx.body().asJsonObject();
        String username = body.getString("username");
        String email = body.getString("email");
        String password = body.getString("password");

        //logger.info("Creating user with username: "+username+ "email: "+ email);
        if (username == null || email == null || password == null) {
            // If any required field is missing, return a 400 error
            errorHandler.handleError(400, ctx, "Missing required fields: username, email or password");
            return;
        }
        logger.info("Creating user with username: "+username+ " email: "+ email + " password: "+ password);

        userService.createUser(username, email,password, res -> {
            if (res.succeeded()) {
                ctx.response().setStatusCode(201).end("User created and saved in DB.");
                logger.debug("Created user in database");

                // Publish user creation event
                eventBus.publish("user.created", body);

                logger.info("Event published: user.created with data: {}"+ body.encode());
            } else {
                ctx.response()
                        .setStatusCode(500)
                        .end("Failed to create user.");
                logger.error("Failed to create user in database", res.cause());
            }
        });
    }


}
