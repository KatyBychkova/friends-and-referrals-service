package ru.mephi.hackathon.friends.users;

import java.sql.Connection;
import java.sql.SQLException;

final class ReferralRepository {
    boolean loginTaken(Connection db, String login) throws SQLException {
        try (var query = db.prepareStatement("SELECT 1 FROM users WHERE login = ?")) {
            query.setString(1, login);
            try (var result = query.executeQuery()) {
                return result.next();
            }
        }
    }

    Long findInviter(Connection db, String code) throws SQLException {
        try (var query = db.prepareStatement("SELECT id FROM users WHERE referral_code = ?")) {
            query.setString(1, code);
            try (var result = query.executeQuery()) {
                return result.next() ? result.getLong(1) : null;
            }
        }
    }

    // При совпадении кода вставка пропускается. Остальные ошибки остаются видимыми.
    Long insert(Connection db, String login, String code, Long inviter) throws SQLException {
        try (var query = db.prepareStatement("""
                INSERT INTO users(login, referral_code, inviter_id) VALUES (?, ?, ?)
                ON CONFLICT(referral_code) DO NOTHING RETURNING id
                """)) {
            query.setString(1, login);
            query.setString(2, code);
            query.setObject(3, inviter);
            try (var result = query.executeQuery()) {
                return result.next() ? result.getLong(1) : null;
            }
        }
    }

    String code(Connection db, long id) throws SQLException {
        try (var query = db.prepareStatement("SELECT referral_code FROM users WHERE id = ?")) {
            query.setLong(1, id);
            try (var result = query.executeQuery()) {
                if (!result.next()) throw new SQLException("Missing current user");
                return result.getString(1);
            }
        }
    }

    record Contact(long id, String login) {}

    java.util.List<Contact> invited(Connection db, long id) throws SQLException {
        try (var query = db.prepareStatement("SELECT id, login FROM users WHERE inviter_id = ? ORDER BY id")) {
            query.setLong(1, id);
            try (var result = query.executeQuery()) {
                var items = new java.util.ArrayList<Contact>();
                while (result.next()) items.add(new Contact(result.getLong(1), result.getString(2)));
                return items;
            }
        }
    }
}
