package ru.mephi.hackathon.friends.friends;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class FriendshipRepository {
    public boolean exists(Connection connection, long firstUserId, long secondUserId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT 1 FROM friendships WHERE user_low_id = ? AND user_high_id = ?
                """)) {
            query.setLong(1, Math.min(firstUserId, secondUserId));
            query.setLong(2, Math.max(firstUserId, secondUserId));
            try (ResultSet rows = query.executeQuery()) {
                return rows.next();
            }
        }
    }

    public void insert(Connection connection, long firstUserId, long secondUserId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO friendships (user_low_id, user_high_id) VALUES (?, ?)
                """)) {
            insert.setLong(1, Math.min(firstUserId, secondUserId));
            insert.setLong(2, Math.max(firstUserId, secondUserId));
            insert.executeUpdate();
        }
    }
}
