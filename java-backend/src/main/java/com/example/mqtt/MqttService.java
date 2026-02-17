package com.example.mqtt;

import io.netty.handler.codec.mqtt.MqttQoS;
import io.vertx.core.json.JsonObject;
import io.vertx.mqtt.MqttClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MqttService {

    private final MqttClient mqttClient;

    private static final Logger logger = LoggerFactory.getLogger(MqttService.class);
    final String mqttMessagePrefix = System.getenv("MQTT_MESSAGE_PREFIX") != null ? System.getenv("MQTT_MESSAGE_PREFIX") : "group-38/";

    public MqttService(MqttClient mqttClient) {
        this.mqttClient = mqttClient;
    }


    /*public void publishGameCreated(JsonObject gameData) {
        String gameId = gameData.getString("gameId");
        mqttClient.publish( mqttMessagePrefix + "simon/game/" + gameId +  "/created", gameData.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published game created: {}", gameId);
    }

    public void publishGameJoin(JsonObject body) {
        String gameId = body.getString("gameId");
        mqttClient.publish(mqttMessagePrefix + "simon/game/" + gameId + "/join", body.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published player {} joined the game: {}", body.getString("username"), gameId);
    }

    public void publishGameStart() {
        JsonObject data = new JsonObject().put("action", "start");
        mqttClient.publish( mqttMessagePrefix + "simon/game/start", data.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published game start: {}", data);
    }*/

    public void publishGameStop() {
        JsonObject data = new JsonObject().put("action", "stop");
        mqttClient.publish(mqttMessagePrefix + "simon/game/stop", data.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published game stop: {}", data);
    }

    public void publishUpdatePlayerStatus(JsonObject body) {
        String gameId = body.getString("gameId");
        mqttClient.publish(mqttMessagePrefix + "simon/game/player/status", body.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        //logger.info("📡 MQTT published player status update for game: {}", gameId);
    }

    public void publishColorSequence(JsonObject colorSequence) {
        String gameId = colorSequence.getString("gameId");
        mqttClient.publish(mqttMessagePrefix + "simon/game/" + "color/sequence", colorSequence.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published color sequence for game: {}", gameId);
    }

    public void publishGameScores(JsonObject scoreData) {
        String gameId = scoreData.getString("gameId");
        mqttClient.publish(mqttMessagePrefix + "simon/game/" + "scores/updated", scoreData.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published game scores updated for game: {}", gameId);
    }

    public void publishPlayerEliminated(JsonObject eliminationInfo) {
        String gameId = eliminationInfo.getString("gameId");
        mqttClient.publish(mqttMessagePrefix + "simon/game/" + "player/eliminated", eliminationInfo.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published player eliminated for game: {}", gameId);
    }

    public void publishGameOver(JsonObject gameOverInfo) {
        String gameId = gameOverInfo.getString("gameId");
        mqttClient.publish(mqttMessagePrefix + "simon/game/" + "over", gameOverInfo.toBuffer(), MqttQoS.AT_MOST_ONCE, false, false);
        logger.info("📡 MQTT published game over for game: {}", gameId);
    }
}
