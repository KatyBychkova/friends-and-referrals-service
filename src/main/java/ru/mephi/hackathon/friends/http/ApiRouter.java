package ru.mephi.hackathon.friends.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.users.UserRepository;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

public final class ApiRouter implements HttpHandler {
    private static final System.Logger LOG = System.getLogger(ApiRouter.class.getName());

    private final Database database;
    private final UserRepository users;
    private final Map<ApiEndpoint, ApiHandler> handlers;

    public ApiRouter(Database database, UserRepository users, Map<ApiEndpoint, ApiHandler> handlers) {
        this.database = database;
        this.users = users;
        this.handlers = Map.copyOf(handlers);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                JsonHttp.write(exchange, dispatch(exchange));
            } catch (ApiException expected) {
                JsonHttp.write(exchange, expected.response());
            } catch (SQLException | JsonProcessingException | RuntimeException unexpected) {
                LOG.log(System.Logger.Level.ERROR, "Ошибка обработки HTTP-запроса", unexpected);
                ApiError error = ApiError.INTERNAL_ERROR;
                JsonHttp.write(exchange, error.response(error.message()));
            }
        }
    }

    private ApiResponse dispatch(HttpExchange exchange) throws IOException, SQLException {
        String path = exchange.getRequestURI().getRawPath();
        Set<String> allowedMethods = new LinkedHashSet<>();
        for (ApiEndpoint endpoint : ApiEndpoint.values()) {
            Matcher pathMatch = endpoint.matchPath(path);
            if (!pathMatch.matches()) {
                continue;
            }
            if (!endpoint.method().equals(exchange.getRequestMethod())) {
                allowedMethods.add(endpoint.method());
                continue;
            }

            Long currentUserId = endpoint.requiresUser() ? requireUserId(exchange) : null;
            Long pathId = pathMatch.groupCount() == 0 ? null
                    : requirePositiveId(pathMatch.group(1), ApiError.INVALID_REQUEST);
            ApiHandler handler = handlers.get(endpoint);
            if (handler == null) {
                throw new ApiException(ApiError.NOT_IMPLEMENTED);
            }
            return handler.handle(new ApiRequest(exchange.getRequestBody(), currentUserId, pathId));
        }

        if (!allowedMethods.isEmpty()) {
            exchange.getResponseHeaders().set("Allow", String.join(", ", allowedMethods));
            throw new ApiException(ApiError.METHOD_NOT_ALLOWED);
        }
        throw new ApiException(ApiError.ROUTE_NOT_FOUND);
    }

    private long requireUserId(HttpExchange exchange) throws SQLException {
        List<String> values = exchange.getRequestHeaders().get("X-User-Id");
        if (values == null || values.size() != 1) {
            throw new ApiException(ApiError.INVALID_USER_ID);
        }

        long userId = requirePositiveId(values.get(0), ApiError.INVALID_USER_ID);
        try (Connection connection = database.open()) {
            if (!users.exists(connection, userId)) {
                throw new ApiException(ApiError.INVALID_USER_ID);
            }
        }
        return userId;
    }

    private static long requirePositiveId(String value, ApiError error) {
        long id;
        try {
            id = Long.parseLong(value);
        } catch (NumberFormatException malformed) {
            throw new ApiException(error);
        }
        if (id <= 0) {
            throw new ApiException(error);
        }
        return id;
    }
}
