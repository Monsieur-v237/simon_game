package com.example.http;

import io.vertx.core.AbstractVerticle;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.BodyHandler;
import io.vertx.ext.web.handler.CorsHandler;
// Cookie parsing is built-in in Vert.x Web 4.x; no explicit CookieHandler needed
import io.vertx.ext.web.handler.StaticHandler;
import io.vertx.ext.web.openapi.RouterBuilder;
import io.vertx.ext.web.openapi.RouterBuilderOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

public class HttpServerVerticle extends AbstractVerticle {

    private static final Logger logger = LoggerFactory.getLogger(HttpServerVerticle.class);

    public Router router;

    @Override
    public void start() {
        router = Router.router(vertx);

        // Configure Router
        router.route().handler(BodyHandler.create());

        // CORS Configuration
        Set<String> allowedHeaders = Set.of(
            "x-requested-with",
            "Access-Control-Allow-Origin",
            "origin",
            "Content-Type",
            "accept",
            "Authorization"
        );
        router.route().handler(CorsHandler.create()
    .addRelativeOrigin(".*")
    .allowCredentials(true)
    .allowedMethod(io.vertx.core.http.HttpMethod.GET)
    .allowedMethod(io.vertx.core.http.HttpMethod.POST)
    .allowedMethod(io.vertx.core.http.HttpMethod.PUT)
    .allowedMethod(io.vertx.core.http.HttpMethod.DELETE)
    .allowedMethod(io.vertx.core.http.HttpMethod.OPTIONS)
    .allowedHeader("Content-Type")
    .allowedHeader("Authorization"));


        router.route("/swagger-ui/*").handler(
                StaticHandler.create("swagger-ui")
        );

        // Sert le fichier openapi.yaml sur /api/docs/openapi.yaml
        router.route("/api/docs/openapi.yaml").handler(ctx -> {
                    ctx.response().sendFile("openapi.yaml", ar -> {
                        if (ar.failed()) {
                            logger.error("Failed to send OpenAPI spec: {}", ar.cause().getMessage());
                        }
                    });
                }
        );

        // OpenAPI Configuration
        RouterBuilder.create(vertx, "openapi.yaml", ar -> {
            if (ar.succeeded()) {
                RouterBuilder routerBuilder = ar.result();
                RouterBuilderOptions options = new RouterBuilderOptions().setMountNotImplementedHandler(true);
                routerBuilder.setOptions(options);
                router.mountSubRouter("/api/docs", routerBuilder.createRouter());
            } else {
                logger.error("Failed to load OpenAPI spec: {}", ar.cause().getMessage());
            }
        });

        vertx.createHttpServer()
            .requestHandler(router)
            .listen(8080, http -> {
                if (http.succeeded()) {
                    logger.info("HTTP server (updated) started on port 8080");
                } else {
                    logger.error("Failed to start HTTP server: {}", http.cause().getMessage());
                }
            });
    }
}