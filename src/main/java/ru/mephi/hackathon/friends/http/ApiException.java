package ru.mephi.hackathon.friends.http;

public final class ApiException extends RuntimeException {
    private final ApiError error;

    public ApiException(ApiError error) {
        this(error, error.message());
    }

    public ApiException(ApiError error, String message) {
        super(message);
        this.error = error;
    }

    ApiResponse response() {
        return error.response(getMessage());
    }
}
