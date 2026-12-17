package ru.mephi.hackathon.friends.requests;

import com.fasterxml.jackson.databind.JsonNode;
import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.friends.FriendshipRepository;
import ru.mephi.hackathon.friends.http.ApiError;
import ru.mephi.hackathon.friends.http.ApiException;
import ru.mephi.hackathon.friends.http.ApiRequest;
import ru.mephi.hackathon.friends.http.ApiResponse;
import ru.mephi.hackathon.friends.users.UserRepository;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

public final class FriendRequestHandler {
    private final FriendRequestService service;

    public FriendRequestHandler(Database database, UserRepository users, FriendshipRepository friendships) {
        service = new FriendRequestService(database, users, friendships);
    }

    public ApiResponse send(ApiRequest request) throws IOException, SQLException {
        JsonNode recipientId = request.readJsonObject().path("recipientId");
        if (!recipientId.isIntegralNumber() || !recipientId.canConvertToLong() || recipientId.longValue() <= 0) {
            throw new ApiException(ApiError.INVALID_REQUEST);
        }
        return ApiResponse.ok(service.send(request.currentUserId(), recipientId.longValue()));
    }

    public ApiResponse incoming(ApiRequest request) throws SQLException {
        return ApiResponse.ok(Map.of("items", service.incoming(request.currentUserId())));
    }

    public ApiResponse accept(ApiRequest request) throws SQLException {
        return ApiResponse.ok(service.accept(request.currentUserId(), request.pathId()));
    }

    public ApiResponse reject(ApiRequest request) throws SQLException {
        return ApiResponse.ok(service.reject(request.currentUserId(), request.pathId()));
    }
}
