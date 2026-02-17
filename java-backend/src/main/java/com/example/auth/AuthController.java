package com.example.auth;

import com.example.http.HttpController;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.core.http.Cookie;
import io.vertx.core.http.CookieSameSite;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class AuthController implements HttpController {

    private final AuthService authService;

    public AuthController(Vertx vertx) {
        String jwtSecret = System.getenv("JWT_SECRET");
        this.authService = new AuthService(vertx, jwtSecret);
    }

    @Override
    public void registerRoutes(Router router) {
        router.post("/api/auth/register").handler(this::handleRegister);
        router.post("/api/auth/login").handler(this::handleLogin);
        router.post("/api/auth/refresh").handler(this::handleRefresh);
        router.post("/api/auth/logout").handler(this::handleLogout);
    }

    private void handleRegister(RoutingContext ctx) {
        JsonObject body = ctx.body().asJsonObject();
        String username = body.getString("username");
        String email = body.getString("email");
        String password = body.getString("password");
        authService.register(username, email, password, ar -> {
            if (ar.succeeded()) {
                ctx.response().setStatusCode(201).end(ar.result().encode());
            } else {
                ctx.response().setStatusCode(400).end(new JsonObject().put("error", ar.cause().getMessage()).encode());
            }
        });
    }

    private void handleLogin(RoutingContext ctx) {
        JsonObject body = ctx.body().asJsonObject();
        String identifier = body.getString("identifier"); // username or email
        String password = body.getString("password");

        if (identifier == null || password == null) {
            ctx.response().setStatusCode(400).end(new JsonObject().put("error", "Missing credentials").encode());
            return;
        }

        authService.login(identifier, password, ar -> {
            if (ar.succeeded()) {
                JsonObject tokens = ar.result();

                // Set httpOnly cookies for tokens
                Cookie access = Cookie.cookie("accessToken", tokens.getString("accessToken"));
                access.setHttpOnly(true).setPath("/").setSameSite(CookieSameSite.LAX);
                Cookie refresh = Cookie.cookie("refreshToken", tokens.getString("refreshToken"));
                refresh.setHttpOnly(true).setPath("/api/auth").setMaxAge(60L * 60 * 24 * 7).setSameSite(CookieSameSite.LAX);

                log.info("User {} logged in successfully", identifier);
                log.info("Generated tokens (AuthController): {}", tokens.encodePrettily());
                ctx.response().addCookie(access).addCookie(refresh)
                        .setStatusCode(200)
                        .end(new JsonObject()
                                .put("userId", tokens.getString("userId"))
                                .put("username", tokens.getString("username"))
                                .encode());
            } else {
                ctx.response().setStatusCode(401).end(new JsonObject().put("error", "Invalid credentials").encode());
            }
        });
    }

    private void handleRefresh(RoutingContext ctx) {
        Cookie cookie = ctx.request().getCookie("refreshToken");
        String refreshToken = cookie != null ? cookie.getValue() : null;
        authService.refresh(refreshToken, ar -> {
            if (ar.succeeded()) {
                String newAccess = ar.result().getString("accessToken");
                Cookie access = Cookie.cookie("accessToken", newAccess);
                access.setHttpOnly(true).setPath("/").setSameSite(CookieSameSite.LAX);
                ctx.response().addCookie(access)
                        .setStatusCode(200)
                        .end(new JsonObject().put("status", "refreshed").encode());
            } else {
                ctx.response().setStatusCode(401).end(new JsonObject().put("error", ar.cause().getMessage()).encode());
            }
        });
    }

    private void handleLogout(RoutingContext ctx) {
        // Expire cookies
        Cookie expiredAccess = Cookie.cookie("accessToken", "");
        expiredAccess.setHttpOnly(true).setPath("/").setMaxAge(0);
        Cookie expiredRefresh = Cookie.cookie("refreshToken", "");
        expiredRefresh.setHttpOnly(true).setPath("/api/auth").setMaxAge(0);

        ctx.response().addCookie(expiredAccess).addCookie(expiredRefresh)
                .setStatusCode(200)
                .end(new JsonObject().put("status", "logged_out").encode());
    }
}


