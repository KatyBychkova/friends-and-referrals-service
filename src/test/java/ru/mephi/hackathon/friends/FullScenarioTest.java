package ru.mephi.hackathon.friends;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import ru.mephi.hackathon.friends.db.Database;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FullScenarioTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final String REQUESTS = "/api/friend-requests";
    private static final String FRIENDS = "/api/me/friends";
    private static final String CODE = "/api/me/referral-code";
    private static final String INVITED = "/api/me/invited-users";

    @TempDir Path temp;
    private Database db;
    private HttpServer server;

    @BeforeEach
    void prepare() throws Exception {
        start();
        ScenarioUsers.insert(db);
    }

    private void start() throws Exception {
        db = new Database(temp.resolve("scenario.sqlite"));
        db.initialize();
        server = Main.createServer(0, db);
        server.start();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s01_codeIsPermanent() throws Exception {
        var first = get(CODE, 1);
        assertEquals("DEMO0001", first.path("referralCode").textValue());
        assertEquals(first, get(CODE, 1));
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s02_invitationDoesNotCreateFriendship() throws Exception {
        var user = invitedUser();
        long id = user.get("id").longValue();
        assertEquals(user.get("referralCode"), get(CODE, id).get("referralCode"));
        assertEquals(1, count("SELECT count(*) FROM users WHERE login='user6' AND inviter_id=1"));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
        assertEquals(0, count("SELECT count(*) FROM friend_requests"));
        friends(1);
        friends(id);
        checkInvitation(id);
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s03_badCodeLeavesLoginAvailable() throws Exception {
        var before = get(INVITED, 1);
        error(400, "INVALID_REFERRAL_CODE", register("user6", "ZZZZ9999"));
        assertEquals(5, count("SELECT count(*) FROM users"));
        assertEquals(0, count("SELECT count(*) FROM users WHERE inviter_id IS NOT NULL"));
        assertEquals(before, get(INVITED, 1));
        invitedUser();
    }

    @Test
    void s04_requestStartsPending() throws Exception {
        send(2, 3);
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE sender_id=2 AND recipient_id=3 AND status='pending'"));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
    }

    @Test
    void s05_incomingIsPrivateAndPendingOnly() throws Exception {
        var pending = send(2, 3);
        assertEquals(JSON.createArrayNode().add(pending), incoming(3));
        assertEquals(0, incoming(2).size());
        assertEquals(0, incoming(4).size());
        decide(3, pending, "accept");
        assertEquals(0, incoming(3).size());
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s06_acceptCreatesOneMutualFriendship() throws Exception {
        var request = send(2, 3);
        decide(3, request, "accept");
        error(409, "REQUEST_STATUS_CONFLICT", decision(3, request, "reject"));
        error(409, "ALREADY_FRIENDS", postRequest(3, 2));
        friends(2, 3);
        friends(3, 2);
        assertEquals(1, count("SELECT count(*) FROM friendships WHERE user_low_id=2 AND user_high_id=3"));
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status='accepted'"));
    }

    @Test
    void s07_rejectionKeepsHistoryAndAllowsRetry() throws Exception {
        var request = send(2, 3);
        decide(3, request, "reject");
        decide(3, request, "reject");
        error(409, "REQUEST_STATUS_CONFLICT", decision(3, request, "accept"));
        assertEquals(0, incoming(3).size());
        assertEquals(0, count("SELECT count(*) FROM friendships"));
        assertNotEquals(request.get("id"), send(2, 3).get("id"));
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status='rejected'"));
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status='pending'"));
    }

    @Test
    void s08_otherUsersAndOppositeRequestCannotChangePending() throws Exception {
        var request = send(2, 3);
        error(403, "FORBIDDEN", decision(4, request, "accept"));
        error(403, "FORBIDDEN", decision(2, request, "reject"));
        error(409, "OPPOSITE_REQUEST_PENDING", postRequest(3, 2));
        assertEquals(JSON.createArrayNode().add(request), incoming(3));
        assertEquals(1, count("SELECT count(*) FROM friend_requests"));
        assertEquals(0, count("SELECT count(*) FROM friendships"));
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s09_friendsRemainSortedAndPrivate() throws Exception {
        decide(3, send(2, 3), "accept");
        friends(2, 3);
        friends(3, 2);
        friends(2, 3);
        friends(3, 2);
        decide(2, send(1, 2), "accept");
        friends(2, 1, 3);
        friends(4);
        remove(2, 3);
        friends(2, 1);
        friends(3);
        friends(1, 2);
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s10_registrationWithoutCodeAndDuplicateLogin() throws Exception {
        var user = ok(register("user6", null));
        checkUser(user);
        assertTrue(user.path("inviterId").isNull());
        error(409, "LOGIN_ALREADY_EXISTS", register("user6", null));
        error(409, "LOGIN_ALREADY_EXISTS", register("user6", user.get("referralCode").textValue()));
        error(409, "LOGIN_ALREADY_EXISTS", register("user6", "DEMO0001"));
        assertEquals(6, count("SELECT count(*) FROM users"));
        assertEquals(0, count("SELECT count(*) FROM users WHERE inviter_id IS NOT NULL"));
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s11_onlyInviterSeesNewUser() throws Exception {
        long id = invitedUser().get("id").longValue();
        checkInvitation(id);
        var empty = get(INVITED, 2);
        assertEquals(0, empty.path("count").asInt(-1));
        assertEquals(JSON.createArrayNode(), empty.get("items"));
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s12_deletingTwicePreservesInvitationAndOldDecision() throws Exception {
        long id = invitedUser().get("id").longValue();
        var request = send(1, id);
        decide(id, request, "accept");
        friends(id, 1);
        friends(1, id);
        remove(id, 1);
        friends(1);
        friends(id);
        remove(id, 1);
        decide(id, request, "accept");
        friends(1);
        friends(id);
        checkInvitation(id);
        assertEquals(0, count("SELECT count(*) FROM friendships"));
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status='accepted'"));
        assertEquals(1, count("SELECT count(*) FROM users WHERE login='user6' AND inviter_id=1"));
    }

    @Test
    @EnabledIfSystemProperty(named = "fullScenarios", matches = "true")
    void s13_retriesAndRestartPreserveState() throws Exception {
        var user = invitedUser();
        long id = user.get("id").longValue();
        var request = send(2, 3);
        assertEquals(request, send(2, 3));
        decide(3, request, "accept");
        decide(3, request, "accept");
        var pending = send(4, 5);
        var rejected = send(1, 4);
        decide(4, rejected, "reject");
        stop();
        start();
        assertEquals(user.get("referralCode"), get(CODE, id).get("referralCode"));
        assertEquals("DEMO0001", get(CODE, 1).path("referralCode").asText());
        checkInvitation(id);
        friends(2, 3);
        friends(3, 2);
        assertEquals(JSON.createArrayNode().add(pending), incoming(5));
        assertEquals(1, count("SELECT count(*) FROM friendships"));
        assertEquals(3, count("SELECT count(*) FROM friend_requests"));
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status='accepted'"));
        assertEquals(1, count("SELECT count(*) FROM friend_requests WHERE status='rejected'"));
        error(409, "REQUEST_STATUS_CONFLICT", decision(4, rejected, "accept"));
        decide(3, request, "accept");
        assertEquals(1, count("SELECT count(*) FROM friendships"));
    }

    private JsonNode invitedUser() throws Exception {
        var user = ok(register("user6", "DEMO0001"));
        checkUser(user);
        assertEquals(1, user.path("inviterId").asLong(-1));
        return user;
    }

    private void checkUser(JsonNode user) throws Exception {
        assertTrue(user.path("id").isIntegralNumber() && user.get("id").asLong() > 5);
        assertEquals("user6", user.path("login").textValue());
        assertTrue(user.path("referralCode").asText().matches("[A-Z0-9]{8}"));
        assertEquals(6, count("SELECT count(DISTINCT referral_code) FROM users"));
    }

    private void checkInvitation(long id) throws Exception {
        var list = get(INVITED, 1);
        assertEquals(1, list.path("count").asInt(-1));
        assertEquals(JSON.readTree("[{\"id\":" + id + ",\"login\":\"user6\"}]"), list.get("items"));
    }

    private HttpResponse<String> register(String login, String code) throws Exception {
        var body = JSON.createObjectNode().put("login", login);
        if (code != null) body.put("referralCode", code);
        return call("POST", "/api/users", 0, body.toString());
    }

    private void friends(long user, long... ids) throws Exception {
        var expected = JSON.createArrayNode();
        for (long id : ids) expected.addObject().put("id", id).put("login", "user" + id);
        assertEquals(JSON.readTree(expected.toString()), get(FRIENDS, user).get("items"));
    }

    private void remove(long user, long friend) throws Exception {
        var response = call("DELETE", FRIENDS + "/" + friend, user, null);
        assertEquals(204, response.statusCode(), response.body());
        assertEquals("", response.body());
    }

    private JsonNode incoming(long user) throws Exception {
        var items = get(REQUESTS + "/incoming", user).path("items");
        assertTrue(items.isArray());
        return items;
    }

    private HttpResponse<String> postRequest(long from, long to) throws Exception {
        return call("POST", REQUESTS, from, JSON.writeValueAsString(Map.of("recipientId", to)));
    }

    private JsonNode send(long from, long to) throws Exception {
        var request = ok(postRequest(from, to));
        assertTrue(request.path("id").isIntegralNumber() && request.get("id").asLong() > 0);
        assertEquals(from, request.path("senderId").asLong());
        assertEquals(to, request.path("recipientId").asLong());
        assertEquals("pending", request.path("status").textValue());
        return request;
    }

    private HttpResponse<String> decision(long user, JsonNode request, String action) throws Exception {
        return call("POST", REQUESTS + "/" + request.get("id").asLong() + "/" + action, user, null);
    }

    private void decide(long user, JsonNode request, String action) throws Exception {
        var result = ok(decision(user, request, action));
        assertEquals(request.get("id"), result.get("id"));
        assertEquals(action.equals("accept") ? "accepted" : "rejected", result.path("status").asText());
    }

    private JsonNode get(String route, long user) throws Exception {
        return ok(call("GET", route, user, null));
    }

    private HttpResponse<String> call(String method, String route, long user, String body) throws Exception {
        var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + route);
        var builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5));
        if (user > 0) builder.header("X-User-Id", Long.toString(user));
        if (body != null) builder.header("Content-Type", "application/json");
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode ok(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode(), response.uri() + " " + response.body());
        return JSON.readTree(response.body());
    }

    private void error(int status, String code, HttpResponse<String> response) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        var error = JSON.readTree(response.body()).path("error");
        assertEquals(code, error.path("code").textValue());
        assertFalse(error.path("message").asText().isBlank());
    }

    private int count(String sql) throws Exception {
        try (var connection = db.open(); var statement = connection.createStatement();
             var rows = statement.executeQuery(sql)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }
}
