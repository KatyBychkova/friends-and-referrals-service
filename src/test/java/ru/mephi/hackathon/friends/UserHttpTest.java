package ru.mephi.hackathon.friends;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.mephi.hackathon.friends.db.Database;

import ru.mephi.hackathon.friends.http.ApiEndpoint;
import ru.mephi.hackathon.friends.users.UserHandler;
import ru.mephi.hackathon.friends.users.UserRepository;
import ru.mephi.hackathon.friends.requests.FriendRequestHandler;
import ru.mephi.hackathon.friends.friends.FriendshipRepository;

import java.util.Map;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserHttpTest {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String REQUESTS = "/api/friend-requests";

    @TempDir
    Path directory;

    private Database database;
    private HttpServer server;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(directory.resolve("test.sqlite"));
        database.initialize();
        startServer();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }


    private static final String CODE = "/api/me/referral-code";
    private static final String INVITED = "/api/me/invited-users";

    private HttpResponse<String> register(String login, String code) throws Exception {
        var body = JSON.createObjectNode().put("login", login).put("referralCode", code);
        return send("POST", "/api/users", 0, body.toString());
    }

    @Test
    void codeSurvivesRestart() throws Exception {
        var first = readOk(register("  Анна  ", null));
        assertEquals("Анна", first.get("login").asText());
        assertTrue(first.get("inviterId").isNull());
        var code = first.get("referralCode").asText();
        assertTrue(code.matches("[A-Z0-9]{8}"));
        assertEquals(code, readOk(send("GET", CODE, 1, null)).get("referralCode").asText());
        stopServer();
        database.initialize();
        startServer();
        assertEquals(code, readOk(send("GET", CODE, 1, null)).get("referralCode").asText());
    }

    @Test
    void invitationsSurviveFriendshipRemoval() throws Exception {
        var first = readOk(send("POST", "/api/users", 0, "{\"login\":\"anna\"}"));
        var code = first.get("referralCode").asText();
        assertEquals(1, readOk(register("max", code)).get("inviterId").asLong());
        readOk(register("olga", code));
        var list = readOk(send("GET", INVITED, 1, null));
        assertEquals(2, list.get("count").asInt());
        assertEquals("max", list.at("/items/0/login").asText());
        assertEquals(3, list.at("/items/1/id").asLong());
        assertEquals(0, readOk(send("GET", INVITED, 2, null)).get("count").asInt());
        assertEquals(0, count("SELECT count(*) FROM friendships"));
        var pending = sendRequest(1, 2);
        readOk(decide(2, pending.get("id").asLong(), "accept"));
        assertEquals(1, count("SELECT count(*) FROM friendships"));
        // Обработчик удаления пока не подключён в общем сервере.
        execute("DELETE FROM friendships");
        stopServer();
        startServer();
        assertEquals(list, readOk(send("GET", INVITED, 1, null)));
    }

    @Test
    void invalidInvitationLeavesLoginFree() throws Exception {
        assertError(400, "INVALID_REFERRAL_CODE", register("max", "ZZZZ9999"));
        assertEquals(0, count("SELECT count(*) FROM users"));
        var user = readOk(register("max", null));
        assertError(409, "LOGIN_ALREADY_EXISTS", register("max", user.get("referralCode").asText()));
        assertEquals(0, count("SELECT count(*) FROM users WHERE inviter_id IS NOT NULL"));
    }

    @Test
    void validatesFieldsAndIdentity() throws Exception {
        assertError(401, "INVALID_USER_ID", send("GET", CODE, 0, null));
        assertError(401, "INVALID_USER_ID", send("GET", INVITED, 999, null));
        assertError(400, "INVALID_REQUEST", register("  ", null));
        assertError(400, "INVALID_REFERRAL_CODE", register("anna", "bad"));
        assertError(400, "INVALID_REQUEST", send("POST", "/api/users", 0, "{\"login\":42}"));
    }

    private void startServer() throws Exception {
        // Подключаем обработчики только на тестовом сервере до интеграции в Main.
        var users = new UserHandler(database);
        var requests = new FriendRequestHandler(database, new UserRepository(), new FriendshipRepository());
        server = Main.createServer(0, database, Map.of(
                ApiEndpoint.REGISTER_USER, users::register,
                ApiEndpoint.GET_REFERRAL_CODE, users::code,
                ApiEndpoint.GET_INVITED_USERS, users::invited,
                ApiEndpoint.SEND_FRIEND_REQUEST, requests::send,
                ApiEndpoint.ACCEPT_FRIEND_REQUEST, requests::accept));
        server.start();
    }

    private JsonNode sendRequest(long senderId, long recipientId) throws Exception {
        return readOk(send("POST", REQUESTS, senderId, "{\"recipientId\":" + recipientId + "}"));
    }

    private HttpResponse<String> decide(long userId, long requestId, String decision) throws Exception {
        return send("POST", REQUESTS + "/" + requestId + "/" + decision, userId, null);
    }

    private HttpResponse<String> send(String method, String path, long userId, String body) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5));
        if (userId > 0) request.header("X-User-Id", Long.toString(userId));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        request.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode readOk(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private static void assertError(int status, String code, HttpResponse<String> response) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        assertEquals(code, JSON.readTree(response.body()).get("error").get("code").asText());
    }

    private void execute(String sql) throws Exception {
        try (Connection connection = database.open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private int count(String sql) throws Exception {
        try (Connection connection = database.open(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1);
        }
    }
}
