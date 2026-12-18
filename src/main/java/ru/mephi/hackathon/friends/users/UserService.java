package ru.mephi.hackathon.friends.users;

import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.http.ApiError;
import ru.mephi.hackathon.friends.http.ApiException;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.List;

final class UserService {
    record User(long id, String login, String referralCode, Long inviterId) {}

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private final SecureRandom random = new SecureRandom();
    private final Database database;
    private final ReferralRepository users = new ReferralRepository();

    UserService(Database database) {
        this.database = database;
    }

    private String generateCode() {
        var code = new StringBuilder(8);
        for (int i = 0; i < 8; i++) code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return code.toString();
    }

    synchronized User register(String login, String referralCode) throws SQLException {
        login = login.strip();
        if (login.isEmpty() || login.indexOf(0) >= 0) throw new ApiException(ApiError.INVALID_REQUEST);
        try (var db = database.open()) {
            db.setAutoCommit(false);
            try {
                if (users.loginTaken(db, login)) throw new ApiException(ApiError.LOGIN_ALREADY_EXISTS);
                Long inviter = null;
                if (referralCode != null) {
                    if (!referralCode.matches("[A-Z0-9]{8}")) throw new ApiException(ApiError.INVALID_REFERRAL_CODE);
                    inviter = users.findInviter(db, referralCode);
                    if (inviter == null) throw new ApiException(ApiError.INVALID_REFERRAL_CODE);
                }
                // Создаём пользователя сразу с пригласившим. При коллизии меняем только код.
                Long id;
                String code;
                do {
                    code = generateCode();
                    id = users.insert(db, login, code, inviter);
                } while (id == null);
                db.commit();
                return new User(id, login, code, inviter);
            } catch (SQLException | RuntimeException failure) {
                try {
                    db.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    String code(long id) throws SQLException {
        try (var db = database.open()) {
            return users.code(db, id);
        }
    }

    List<ReferralRepository.Contact> invited(long id) throws SQLException {
        try (var db = database.open()) {
            return users.invited(db, id);
        }
    }
}
