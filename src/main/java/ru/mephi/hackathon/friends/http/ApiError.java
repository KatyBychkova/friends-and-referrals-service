package ru.mephi.hackathon.friends.http;

import java.util.Map;

public enum ApiError {
    INVALID_REQUEST(400, "Некорректный запрос"),
    INVALID_REFERRAL_CODE(400, "Неверный реферальный код"),
    CANNOT_FRIEND_SELF(400, "Нельзя отправить заявку самому себе"),
    INVALID_USER_ID(401, "Укажите ID существующего пользователя в X-User-Id"),
    FORBIDDEN(403, "У пользователя нет права выполнить это действие"),
    USER_NOT_FOUND(404, "Пользователь не найден"),
    FRIEND_REQUEST_NOT_FOUND(404, "Заявка не найдена"),
    ROUTE_NOT_FOUND(404, "Маршрут не найден"),
    METHOD_NOT_ALLOWED(405, "HTTP-метод не поддерживается для этого маршрута"),
    LOGIN_ALREADY_EXISTS(409, "Этот логин уже занят"),
    ALREADY_FRIENDS(409, "Пользователи уже друзья"),
    OPPOSITE_REQUEST_PENDING(409, "Уже есть открытая встречная заявка"),
    REQUEST_STATUS_CONFLICT(409, "Решение по заявке уже принято"),
    INTERNAL_ERROR(500, "Внутренняя ошибка сервиса"),
    NOT_IMPLEMENTED(501, "Обработчик маршрута ещё не подключён");

    private final int status;
    private final String message;

    ApiError(int status, String message) {
        this.status = status;
        this.message = message;
    }

    String message() {
        return message;
    }

    ApiResponse response(String detail) {
        return new ApiResponse(status, Map.of("error", Map.of("code", name(), "message", detail)));
    }
}
