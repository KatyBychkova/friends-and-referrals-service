package ru.mephi.hackathon.friends.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.mephi.hackathon.friends.users.UserRepository;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseTest {
    @TempDir
    Path directory;

    @Test
    void initializesWholeSchemaAndKeepsExistingRows() throws Exception {
        Path path = directory.resolve("data/friends.sqlite");
        Database database = new Database(path);
        database.initialize();
        try (Connection connection = database.open(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO users(id, login, referral_code) VALUES
                    (1, 'user1', 'DEMO0001'), (2, 'user2', 'DEMO0002')
                    """);
            statement.executeUpdate("""
                    INSERT INTO friend_requests(sender_id, recipient_id, status) VALUES (1, 2, 'pending')
                    """);
        }

        Database reopened = new Database(path);
        reopened.initialize();
        try (Connection connection = reopened.open(); Statement statement = connection.createStatement()) {
            assertTrue(new UserRepository().exists(connection, 1));
            assertThrows(SQLException.class, () -> statement.executeUpdate("""
                    INSERT INTO friend_requests(sender_id, recipient_id, status) VALUES (2, 1, 'pending')
                    """));
            assertThrows(SQLException.class, () -> statement.executeUpdate("""
                    INSERT INTO friendships(user_low_id, user_high_id) VALUES (2, 5)
                    """));
            statement.executeUpdate("INSERT INTO friendships(user_low_id, user_high_id) VALUES (1, 2)");
        }
    }
}
