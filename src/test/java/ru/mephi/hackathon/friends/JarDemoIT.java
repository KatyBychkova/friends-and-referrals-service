package ru.mephi.hackathon.friends;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.mephi.hackathon.friends.db.Database;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class JarDemoIT {
    private static final String REQUESTS = "/api/friend-requests";
    private static final Path JAR = Path.of("target", "friends-and-referrals-service.jar");
    private static final Path LOG = Path.of("target", "demo-http.md");
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();
    private final StringBuilder log = new StringBuilder("# Заявки в друзья и перезапуск JAR\n\n");
    @TempDir Path temp;
    private Process server;
    private String base;
    private Database db;

    @Test
    void requestsSurviveProcessRestart() throws Exception {
        Files.deleteIfExists(LOG);
        assertTrue(Files.isRegularFile(JAR), "Сначала выполните mvn clean verify");
        db = new Database(temp.resolve("demo.sqlite"));
        db.initialize();
        ScenarioUsers.insert(db);
        var users = rows("SELECT id, login, referral_code, inviter_id FROM users ORDER BY id");
        assertEquals(5, users.size());
        start("first");

        log.append("## Проверка прав и адресата\n\n");
        error(401, "INVALID_USER_ID", get(0));
        error(401, "INVALID_USER_ID", get(999));
        error(400, "CANNOT_FRIEND_SELF", send(2, 2));
        error(404, "USER_NOT_FOUND", send(2, 999));
        assertTrue(requests().isEmpty());

        log.append("## Отправка, повтор и встречная заявка\n\n");
        var first = ok(send(2, 3));
        long id = first.required("id").asLong();
        assertTrue(id > 0);
        assertEquals("pending", first.required("status").asText());
        assertEquals(first, ok(send(2, 3)));
        assertEquals(JSON.createArrayNode().add(first), ok(get(3)).get("items"));
        assertEquals(JSON.createArrayNode(), ok(get(2)).get("items"));
        error(403, "FORBIDDEN", action(4, id, "accept"));
        error(409, "OPPOSITE_REQUEST_PENDING", send(3, 2));
        assertEquals(List.of(List.of("" + id, "2", "3", "pending")), requests());
        assertTrue(friends().isEmpty());

        log.append("## Отклонение, новая заявка и принятие\n\n");
        var rejected = ok(action(3, id, "reject"));
        assertEquals("rejected", rejected.required("status").asText());
        assertEquals(rejected, ok(action(3, id, "reject")));
        error(409, "REQUEST_STATUS_CONFLICT", action(3, id, "accept"));
        assertTrue(friends().isEmpty());
        long next = ok(send(2, 3)).required("id").asLong();
        assertNotEquals(id, next);
        var accepted = ok(action(3, next, "accept"));
        assertEquals("accepted", accepted.required("status").asText());
        assertEquals(accepted, ok(action(3, next, "accept")));
        assertEquals(JSON.createArrayNode(), ok(get(3)).get("items"));
        error(409, "ALREADY_FRIENDS", send(3, 2));
        var pending = ok(send(4, 5));
        var history = requests();
        assertEquals(List.of(List.of("" + id, "2", "3", "rejected"),
                List.of("" + next, "2", "3", "accepted"),
                List.of(pending.required("id").asText(), "4", "5", "pending")), history);
        assertEquals(List.of(List.of("2", "3")), friends());
        log.append("Перед остановкой в SQLite сохранены заявки ").append(history)
                .append(" и дружба U2 ↔ U3.\n\n");
        stop();

        log.append("## Запуск нового процесса с тем же файлом SQLite\n\n");
        start("restart");
        assertEquals(users, rows("SELECT id, login, referral_code, inviter_id FROM users ORDER BY id"));
        assertEquals(history, requests());
        assertEquals(List.of(List.of("2", "3")), friends());
        assertEquals(JSON.createArrayNode().add(pending), ok(get(5)).get("items"));
        assertEquals(accepted, ok(action(3, next, "accept")));
        assertEquals(List.of(List.of("2", "3")), friends());
        assertEquals(history, requests());
        log.append("Проверка пройдена. Совпали пять пользователей с кодами, три заявки и одна дружба.\n");
        Files.writeString(LOG, log);
    }

    private void start(String label) throws Exception {
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        Path java = Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java");
        Path output = temp.resolve(label + ".log");
        var builder = new ProcessBuilder(java.toString(), "-jar", JAR.toString());
        builder.environment().put("PORT", "0");
        builder.environment().put("DB_PATH", temp.resolve("demo.sqlite").toAbsolutePath().toString());
        server = builder.redirectOutput(output.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        var address = Pattern.compile("(?m)^HTTP (http://127\\.0\\.0\\.1:[0-9]+)\\R");
        while (server.isAlive() && System.nanoTime() < deadline) {
            var match = address.matcher(Files.readString(output, StandardCharsets.ISO_8859_1));
            if (match.find()) {
                base = match.group(1);
                log.append("Процесс Java ").append(server.pid()).append(", адрес ").append(base).append("\n\n");
                return;
            }
            Thread.sleep(50);
        }
        fail("Сервер не сообщил адрес. " + Files.readString(output, StandardCharsets.ISO_8859_1));
    }

    @AfterEach
    void stop() throws Exception {
        if (server != null && server.isAlive()) {
            server.destroy();
            if (!server.waitFor(8, TimeUnit.SECONDS)) {
                server.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
                fail("Процесс не завершился за 8 секунд");
            }
        }
    }

    private HttpResponse<String> send(long from, long to) throws Exception {
        return call("POST", REQUESTS, from, "{\"recipientId\":" + to + "}");
    }

    private HttpResponse<String> get(long user) throws Exception {
        return call("GET", REQUESTS + "/incoming", user, null);
    }

    private HttpResponse<String> action(long user, long id, String action) throws Exception {
        return call("POST", REQUESTS + "/" + id + "/" + action, user, null);
    }

    private HttpResponse<String> call(String method, String path, long user, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(5));
        String fence = "```";
        log.append(fence).append("http\n").append(method).append(" ").append(path).append("\n");
        if (user > 0) {
            builder.header("X-User-Id", Long.toString(user));
            log.append("X-User-Id: ").append(user).append("\n");
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
            log.append("Content-Type: application/json\n\n").append(body).append("\n");
        }
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        var response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        log.append("\nHTTP ").append(response.statusCode()).append("\n").append(response.body())
                .append("\n").append(fence).append("\n\n");
        return response;
    }

    private JsonNode ok(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private void error(int status, String code, HttpResponse<String> response) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        assertEquals(code, JSON.readTree(response.body()).at("/error/code").textValue());
    }

    private List<List<String>> requests() throws Exception {
        return rows("SELECT id, sender_id, recipient_id, status FROM friend_requests ORDER BY id");
    }

    private List<List<String>> friends() throws Exception {
        return rows("SELECT user_low_id, user_high_id FROM friendships ORDER BY 1, 2");
    }

    private List<List<String>> rows(String sql) throws Exception {
        var data = new ArrayList<List<String>>();
        try (var connection = db.open(); var statement = connection.createStatement();
             var result = statement.executeQuery(sql)) {
            int columns = result.getMetaData().getColumnCount();
            while (result.next()) {
                var row = new ArrayList<String>();
                for (int i = 1; i <= columns; i++) row.add(result.getString(i));
                data.add(row);
            }
        }
        return data;
    }
}
