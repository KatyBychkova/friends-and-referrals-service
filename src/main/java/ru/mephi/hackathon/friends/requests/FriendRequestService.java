package ru.mephi.hackathon.friends.requests;

import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.friends.FriendshipRepository;
import ru.mephi.hackathon.friends.http.ApiError;
import ru.mephi.hackathon.friends.http.ApiException;
import ru.mephi.hackathon.friends.users.UserRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

final class FriendRequestService {
    private final Database database;
    private final UserRepository users;
    private final FriendshipRepository friendships;
    private final FriendRequestRepository requests = new FriendRequestRepository();

    FriendRequestService(Database database, UserRepository users, FriendshipRepository friendships) {
        this.database = database;
        this.users = users;
        this.friendships = friendships;
    }

    FriendRequest send(long senderId, long recipientId) throws SQLException {
        if (senderId == recipientId) {
            throw new ApiException(ApiError.CANNOT_FRIEND_SELF);
        }
        return inTransaction(connection -> {
            if (!users.exists(connection, recipientId)) {
                throw new ApiException(ApiError.USER_NOT_FOUND);
            }
            if (friendships.exists(connection, senderId, recipientId)) {
                throw new ApiException(ApiError.ALREADY_FRIENDS);
            }
            FriendRequest pending = requests.findPendingForPair(connection, senderId, recipientId);
            if (pending == null) {
                return requests.insert(connection, senderId, recipientId);
            }
            if (pending.senderId() != senderId) {
                throw new ApiException(ApiError.OPPOSITE_REQUEST_PENDING);
            }
            return pending;
        });
    }

    List<FriendRequest> incoming(long recipientId) throws SQLException {
        try (Connection connection = database.open()) {
            return requests.findIncoming(connection, recipientId);
        }
    }

    FriendRequest accept(long recipientId, long requestId) throws SQLException {
        return decide(recipientId, requestId, FriendRequest.ACCEPTED);
    }

    FriendRequest reject(long recipientId, long requestId) throws SQLException {
        return decide(recipientId, requestId, FriendRequest.REJECTED);
    }

    private FriendRequest decide(long recipientId, long requestId, String status) throws SQLException {
        return inTransaction(connection -> {
            FriendRequest request = requests.findById(connection, requestId);
            if (request == null) {
                throw new ApiException(ApiError.FRIEND_REQUEST_NOT_FOUND);
            }
            if (request.recipientId() != recipientId) {
                throw new ApiException(ApiError.FORBIDDEN);
            }
            if (request.status().equals(status)) {
                return request;
            }
            if (!request.status().equals(FriendRequest.PENDING)) {
                throw new ApiException(ApiError.REQUEST_STATUS_CONFLICT);
            }
            requests.updatePendingStatus(connection, requestId, status);
            if (status.equals(FriendRequest.ACCEPTED)) {
                friendships.insert(connection, request.senderId(), request.recipientId());
            }
            return new FriendRequest(requestId, request.senderId(), request.recipientId(), status);
        });
    }

    private FriendRequest inTransaction(RequestOperation operation) throws SQLException {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false);
            try {
                FriendRequest request = operation.run(connection);
                connection.commit();
                return request;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    @FunctionalInterface
    private interface RequestOperation {
        FriendRequest run(Connection connection) throws SQLException;
    }
}
