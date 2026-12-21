package ru.mephi.hackathon.friends.friends;

import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.http.ApiRequest;
import ru.mephi.hackathon.friends.http.ApiResponse;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

public final class FriendshipHandler {
    private final Database database;
    private final FriendshipRepository friendships;

    public FriendshipHandler(Database database, FriendshipRepository friendships) {
        this.database = database;
        this.friendships = friendships;
    }

    public ApiResponse list(ApiRequest request) throws SQLException {
        try (Connection connection = database.open()) {
            return ApiResponse.ok(Map.of("items", friendships.list(connection, request.currentUserId())));
        }
    }

    public ApiResponse remove(ApiRequest request) throws SQLException {
        try (Connection connection = database.open()) {
            friendships.delete(connection, request.currentUserId(), request.pathId());
        }
        return ApiResponse.noContent();
    }
}
