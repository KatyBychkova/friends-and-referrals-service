package ru.mephi.hackathon.friends.http;

import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;

public record ApiRequest(InputStream body, Long currentUserId, Long pathId) {
    public ObjectNode readJsonObject() throws IOException {
        return JsonHttp.readObject(body);
    }
}
