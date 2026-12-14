package ru.mephi.hackathon.friends.users;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class UserRepository {
    public boolean exists(Connection connection, long userId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT 1 FROM users WHERE id = ?")) {
            query.setLong(1, userId);
            try (ResultSet result = query.executeQuery()) {
                return result.next();
            }
        }
    }
}
