package ru.mephi.hackathon.friends;

import ru.mephi.hackathon.friends.db.Database;

import java.sql.SQLException;

final class ScenarioUsers {
    private ScenarioUsers() {}

    static void insert(Database database) throws SQLException {
        try (var connection = database.open(); var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO users (id, login, referral_code) VALUES
                    (1,'user1','DEMO0001'), (2,'user2','DEMO0002'), (3,'user3','DEMO0003'),
                    (4,'user4','DEMO0004'), (5,'user5','DEMO0005')
                    """);
        }
    }
}
