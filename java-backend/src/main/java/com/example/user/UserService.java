package com.example.user;

import com.example.database.DatabaseClient;
import org.mindrot.jbcrypt.BCrypt;
import io.vertx.core.AsyncResult;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;

public class UserService {

    private final UserRepository userRepository;

    public UserService() {
        this.userRepository = new UserRepository();
    }

    public void getUserById(String userId, Handler<AsyncResult<JsonObject>> resultHandler) {
        // Delegate user retrieval to repository
        userRepository.getUserById(userId, resultHandler);

    }
    public void createUser(String username, String email,String password,Handler<AsyncResult<Void>> resultHandler) {
        String hashed = password != null ? BCrypt.hashpw(password, BCrypt.gensalt(12)) : null;
        userRepository.insertUser(username, email, hashed, resultHandler);
    }
}
