package ru.mephi.hackathon.friends;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.mephi.hackathon.friends.db.Database;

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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class FriendRequestHttpTest {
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
        execute("""
                INSERT INTO users (id, login, referral_code) VALUES
                (1, 'user1', 'DEMO0001'), (2, 'user2', 'DEMO0002'), (3, 'user3', 'DEMO0003')
                """);
        startServer();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void sendsOnePendingRequestAndListsItOnlyForTheRecipient() throws Exception {
        JsonNode pending = sendRequest(2, 3);
        assertEquals(2, pending.get("senderId").longValue());
        assertEquals(3, pending.get("recipientId").longValue());
        assertEquals("pending", pending.get("status").asText());
        assertEquals(pending, sendRequest(2, 3));
        assertError(409, "OPPOSITE_REQUEST_PENDING", send("POST", REQUESTS, 3, "{\"recipientId\":2}"));

        JsonNode incoming = incoming(3);
        assertEquals(1, incoming.size());
        assertEquals(pending, incoming.get(0));
        assertEquals(0, incoming(2).size());
        assertEquals(0, incoming(1).size());
        assertEquals(1, count("SELECT count(*) FROM friend_requests"));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
    }

    @Test
    void checksRecipientIdBeforeCreatingARequest() throws Exception {
        for (String body : new String[]{"{}", "{\"recipientId\":\"2\"}", "{\"recipientId\":2.5}",
                "{\"recipientId\":0}", "{\"recipientId\":9223372036854775808}"}) {
            assertError(400, "INVALID_REQUEST", send("POST", REQUESTS, 1, body));
        }
        assertError(400, "CANNOT_FRIEND_SELF", send("POST", REQUESTS, 1, "{\"recipientId\":1}"));
        assertError(404, "USER_NOT_FOUND", send("POST", REQUESTS, 1, "{\"recipientId\":999}"));
        assertEquals(0, count("SELECT count(*) FROM friend_requests"));
    }

    @Test
    void onlyRecipientCanDecideAnExistingRequest() throws Exception {
        JsonNode pending = sendRequest(2, 3);
        long id = pending.get("id").longValue();
        assertError(403, "FORBIDDEN", decide(1, id, "accept"));
        assertError(403, "FORBIDDEN", decide(2, id, "reject"));
        assertError(404, "FRIEND_REQUEST_NOT_FOUND", decide(3, 999, "accept"));
        assertEquals(pending, incoming(3).get(0));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
    }

    @Test
    void rejectsWithoutFriendshipAndAllowsAnotherRequest() throws Exception {
        long firstId = sendRequest(2, 3).get("id").longValue();
        JsonNode rejected = readOk(decide(3, firstId, "reject"));
        assertEquals("rejected", rejected.get("status").asText());
        assertEquals(rejected, readOk(decide(3, firstId, "reject")));
        assertError(409, "REQUEST_STATUS_CONFLICT", decide(3, firstId, "accept"));
        assertEquals(0, incoming(3).size());
        assertEquals(0, count("SELECT count(*) FROM friendships"));

        JsonNode next = sendRequest(2, 3);
        assertNotEquals(firstId, next.get("id").longValue());
        assertEquals("pending", next.get("status").asText());
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status = 'rejected'"));
    }

    @Test
    void acceptsOnceAndKeepsTheDecisionAfterRestartAndFriendshipRemoval() throws Exception {
        long id = sendRequest(3, 2).get("id").longValue();
        JsonNode accepted = readOk(decide(2, id, "accept"));
        assertEquals("accepted", accepted.get("status").asText());
        assertEquals(0, incoming(2).size());

        stopServer();
        database = new Database(directory.resolve("test.sqlite"));
        database.initialize();
        startServer();

        assertEquals(1, count("SELECT count(*) FROM friendships"));
        assertEquals(1, count("SELECT count(*) FROM friendships WHERE user_low_id = 2 AND user_high_id = 3"));
        assertEquals(accepted, readOk(decide(2, id, "accept")));
        assertEquals(1, count("SELECT count(*) FROM friendships"));
        assertError(409, "REQUEST_STATUS_CONFLICT", decide(2, id, "reject"));
        assertError(409, "ALREADY_FRIENDS", send("POST", REQUESTS, 2, "{\"recipientId\":3}"));

        execute("DELETE FROM friendships WHERE user_low_id = 2 AND user_high_id = 3");
        assertEquals(accepted, readOk(decide(2, id, "accept")));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
        assertEquals("pending", sendRequest(3, 2).get("status").asText());
    }

    @Test
    void rollsBackTheDecisionWhenFriendshipCannotBeSaved() throws Exception {
        JsonNode pending = sendRequest(2, 3);
        long id = pending.get("id").longValue();
        execute("""
                CREATE TRIGGER reject_test_insert BEFORE INSERT ON friendships
                BEGIN
                    SELECT RAISE(ABORT, 'test friendship insert');
                END
                """);
        assertError(500, "INTERNAL_ERROR", decide(3, id, "accept"));
        assertEquals(pending, incoming(3).get(0));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
        execute("DROP TRIGGER reject_test_insert");
        assertEquals("accepted", readOk(decide(3, id, "accept")).get("status").asText());
    }

    private void startServer() throws Exception {
        server = Main.createServer(0, database);
        server.start();
    }

    private JsonNode sendRequest(long senderId, long recipientId) throws Exception {
        return readOk(send("POST", REQUESTS, senderId, "{\"recipientId\":" + recipientId + "}"));
    }

    private JsonNode incoming(long userId) throws Exception {
        return readOk(send("GET", REQUESTS + "/incoming", userId, null)).get("items");
    }

    private HttpResponse<String> decide(long userId, long requestId, String decision) throws Exception {
        return send("POST", REQUESTS + "/" + requestId + "/" + decision, userId, null);
    }

    private HttpResponse<String> send(String method, String path, long userId, String body) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                .header("X-User-Id", Long.toString(userId));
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
