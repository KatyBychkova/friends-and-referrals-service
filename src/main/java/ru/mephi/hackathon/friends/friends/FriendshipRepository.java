package ru.mephi.hackathon.friends.friends;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class FriendshipRepository {
    record Friend(long id, String login) {}

    List<Friend> list(Connection connection, long userId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT friend.id, friend.login
                FROM friendships
                JOIN users AS friend ON friend.id = CASE
                    WHEN user_low_id = ? THEN user_high_id ELSE user_low_id
                END
                WHERE user_low_id = ? OR user_high_id = ?
                ORDER BY friend.id
                """)) {
            query.setLong(1, userId);
            query.setLong(2, userId);
            query.setLong(3, userId);
            try (ResultSet rows = query.executeQuery()) {
                List<Friend> friends = new ArrayList<>();
                while (rows.next()) {
                    friends.add(new Friend(rows.getLong("id"), rows.getString("login")));
                }
                return friends;
            }
        }
    }

    void delete(Connection connection, long userId, long friendId) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("""
                DELETE FROM friendships WHERE user_low_id = ? AND user_high_id = ?
                """)) {
            delete.setLong(1, Math.min(userId, friendId));
            delete.setLong(2, Math.max(userId, friendId));
            delete.executeUpdate();
        }
    }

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
