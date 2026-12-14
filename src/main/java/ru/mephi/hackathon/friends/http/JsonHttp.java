package ru.mephi.hackathon.friends.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;

final class JsonHttp {
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private JsonHttp() {
    }

    static ObjectNode readObject(InputStream body) throws IOException {
        JsonNode node;
        try {
            node = MAPPER.readTree(body);
        } catch (JsonProcessingException malformed) {
            throw new ApiException(ApiError.INVALID_REQUEST, "Некорректный JSON");
        }
        if (!(node instanceof ObjectNode object)) {
            throw new ApiException(ApiError.INVALID_REQUEST, "Ожидается объект JSON");
        }
        return object;
    }

    static void write(HttpExchange exchange, ApiResponse response) throws IOException {
        if (response.status() == 204) {
            exchange.sendResponseHeaders(response.status(), -1);
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", "application/json");
        if ("HEAD".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(response.status(), -1);
            return;
        }

        byte[] body = MAPPER.writeValueAsBytes(response.body());
        exchange.sendResponseHeaders(response.status(), body.length);
        exchange.getResponseBody().write(body);
    }
}
