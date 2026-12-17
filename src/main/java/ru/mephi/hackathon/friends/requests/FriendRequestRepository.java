package ru.mephi.hackathon.friends.requests;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

final class FriendRequestRepository {
    FriendRequest insert(Connection connection, long senderId, long recipientId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO friend_requests (sender_id, recipient_id, status)
                VALUES (?, ?, 'pending') RETURNING id
                """)) {
            insert.setLong(1, senderId);
            insert.setLong(2, recipientId);
            try (ResultSet rows = insert.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Не удалось получить ID новой заявки");
                }
                return new FriendRequest(rows.getLong("id"), senderId, recipientId, FriendRequest.PENDING);
            }
        }
    }

    FriendRequest findPendingForPair(Connection connection, long firstId, long secondId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT id, sender_id, recipient_id, status FROM friend_requests
                WHERE status = 'pending'
                  AND min(sender_id, recipient_id) = ?
                  AND max(sender_id, recipient_id) = ?
                """)) {
            query.setLong(1, Math.min(firstId, secondId));
            query.setLong(2, Math.max(firstId, secondId));
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() ? read(rows) : null;
            }
        }
    }

    List<FriendRequest> findIncoming(Connection connection, long recipientId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT id, sender_id, recipient_id, status FROM friend_requests
                WHERE recipient_id = ? AND status = 'pending'
                ORDER BY id
                """)) {
            query.setLong(1, recipientId);
            try (ResultSet rows = query.executeQuery()) {
                List<FriendRequest> requests = new ArrayList<>();
                while (rows.next()) {
                    requests.add(read(rows));
                }
                return requests;
            }
        }
    }

    FriendRequest findById(Connection connection, long requestId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT id, sender_id, recipient_id, status FROM friend_requests WHERE id = ?
                """)) {
            query.setLong(1, requestId);
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() ? read(rows) : null;
            }
        }
    }

    void updatePendingStatus(Connection connection, long requestId, String status) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                UPDATE friend_requests SET status = ? WHERE id = ? AND status = 'pending'
                """)) {
            update.setString(1, status);
            update.setLong(2, requestId);
            if (update.executeUpdate() != 1) {
                throw new SQLException("Не удалось обновить статус заявки " + requestId);
            }
        }
    }

    private static FriendRequest read(ResultSet rows) throws SQLException {
        return new FriendRequest(rows.getLong("id"), rows.getLong("sender_id"),
                rows.getLong("recipient_id"), rows.getString("status"));
    }
}
