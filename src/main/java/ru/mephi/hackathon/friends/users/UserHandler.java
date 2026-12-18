package ru.mephi.hackathon.friends.users;

import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.http.ApiError;
import ru.mephi.hackathon.friends.http.ApiException;
import ru.mephi.hackathon.friends.http.ApiRequest;
import ru.mephi.hackathon.friends.http.ApiResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

public final class UserHandler {
    private final UserService service;

    public UserHandler(Database database) {
        service = new UserService(database);
    }

    public ApiResponse register(ApiRequest request) throws IOException, SQLException {
        var body = request.readJsonObject();
        var login = body.path("login");
        var code = body.path("referralCode");
        if (body.size() > (code.isMissingNode() ? 1 : 2)
                || !login.isTextual() || !(code.isMissingNode() || code.isNull() || code.isTextual())) {
            throw new ApiException(ApiError.INVALID_REQUEST);
        }
        return ApiResponse.ok(service.register(login.textValue(), code.textValue()));
    }

    public ApiResponse code(ApiRequest request) throws SQLException {
        return ApiResponse.ok(Map.of("referralCode", service.code(request.currentUserId())));
    }

    public ApiResponse invited(ApiRequest request) throws SQLException {
        var items = service.invited(request.currentUserId());
        return ApiResponse.ok(Map.of("count", items.size(), "items", items));
    }
}
