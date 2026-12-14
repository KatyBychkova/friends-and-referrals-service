package ru.mephi.hackathon.friends.http;

import java.io.IOException;
import java.sql.SQLException;

@FunctionalInterface
public interface ApiHandler {
    ApiResponse handle(ApiRequest request) throws IOException, SQLException;
}
