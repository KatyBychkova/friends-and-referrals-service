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
import ru.mephi.hackathon.friends.http.ApiError;
import ru.mephi.hackathon.friends.http.ApiException;
import ru.mephi.hackathon.friends.http.ApiResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class HttpScaffoldTest {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path directory;

    private HttpServer server;

    @BeforeEach
    void startServer() throws Exception {
        Database database = new Database(directory.resolve("test.sqlite"));
        database.initialize();
        try (Connection connection = database.open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users(id, login, referral_code) VALUES (2, 'user2', 'DEMO0002')");
        }

        server = Main.createServer(0, database, Map.of(
                ApiEndpoint.REGISTER_USER, request -> ApiResponse.ok(request.readJsonObject()),
                ApiEndpoint.ACCEPT_FRIEND_REQUEST, request -> ApiResponse.ok(
                        Map.of("userId", request.currentUserId(), "requestId", request.pathId())),
                ApiEndpoint.REJECT_FRIEND_REQUEST, request -> {
                    throw new ApiException(ApiError.FORBIDDEN);
                },
                ApiEndpoint.DELETE_FRIEND, request -> ApiResponse.noContent()));
        server.start();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void publicRouteAcceptsJsonWithoutUserIdentity() throws Exception {
        HttpResponse<String> response = send("POST", "/api/users", "{\"login\":\"тест\"}");

        assertEquals(200, response.statusCode());
        assertEquals("тест", JSON.readTree(response.body()).get("login").asText());
    }

    @Test
    void protectedRouteRequiresExactlyOneExistingUserId() throws Exception {
        String path = "/api/friend-requests/1/accept";

        assertError(401, "INVALID_USER_ID", send("POST", path, null));
        for (String invalidId : new String[]{"0", "-2", "abc", "3", "9223372036854775808"}) {
            assertError(401, "INVALID_USER_ID", send("POST", path, null, invalidId));
        }
        assertError(401, "INVALID_USER_ID", send("POST", path, null, "2", "2"));
    }

    @Test
    void passesCheckedUserIdAndResourceIdToHandler() throws Exception {
        HttpResponse<String> response = send("POST", "/api/friend-requests/31/accept", null, "2");
        JsonNode json = JSON.readTree(response.body());

        assertEquals(200, response.statusCode());
        assertEquals(2, json.get("userId").asLong());
        assertEquals(31, json.get("requestId").asLong());
    }

    @Test
    void sendsBadRequestForInvalidPathIdOrMalformedJson() throws Exception {
        assertError(400, "INVALID_REQUEST", send("POST", "/api/friend-requests/-1/accept", null, "2"));
        assertError(400, "INVALID_REQUEST", send("POST", "/api/users", "{\"login\":"));
        assertError(400, "INVALID_REQUEST", send("POST", "/api/users", "{} {}"));
        assertError(400, "INVALID_REQUEST", send("POST", "/api/users", "[]"));
    }

    @Test
    void sendsCommonErrorsForWrongMethodAndUnknownRoute() throws Exception {
        HttpResponse<String> response = send("GET", "/api/users", null);

        assertError(405, "METHOD_NOT_ALLOWED", response);
        assertEquals("POST", response.headers().firstValue("Allow").orElseThrow());
        assertError(404, "ROUTE_NOT_FOUND", send("POST", "/api/users-extra", null));
    }

    @Test
    void preservesFeatureErrorAndEmptyResponse() throws Exception {
        assertError(403, "FORBIDDEN", send("POST", "/api/friend-requests/1/reject", null, "2"));
        HttpResponse<String> response = send("DELETE", "/api/me/friends/5", null, "2");

        assertEquals(204, response.statusCode());
        assertEquals("", response.body());
    }

    @Test
    void missingFeatureHandlerReturns501() throws Exception {
        assertError(501, "NOT_IMPLEMENTED", send("GET", "/api/me/referral-code", null, "2"));
    }

    private HttpResponse<String> send(String method, String path, String body, String... userIds) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5));
        for (String userId : userIds) {
            request.header("X-User-Id", userId);
        }
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json");
            request.method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertError(int status, String code, HttpResponse<String> response) throws Exception {
        assertEquals(status, response.statusCode());
        assertEquals("application/json", response.headers().firstValue("Content-Type").orElseThrow());
        JsonNode error = JSON.readTree(response.body()).get("error");
        assertEquals(code, error.get("code").asText());
        assertFalse(error.get("message").asText().isBlank());
    }
}
