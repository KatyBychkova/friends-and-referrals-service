package ru.mephi.hackathon.friends.http;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public enum ApiEndpoint {
    REGISTER_USER("POST", "/api/users", false),
    GET_REFERRAL_CODE("GET", "/api/me/referral-code", true),
    GET_INVITED_USERS("GET", "/api/me/invited-users", true),
    SEND_FRIEND_REQUEST("POST", "/api/friend-requests", true),
    GET_INCOMING_REQUESTS("GET", "/api/friend-requests/incoming", true),
    ACCEPT_FRIEND_REQUEST("POST", "/api/friend-requests/([^/]+)/accept", true),
    REJECT_FRIEND_REQUEST("POST", "/api/friend-requests/([^/]+)/reject", true),
    GET_FRIENDS("GET", "/api/me/friends", true),
    DELETE_FRIEND("DELETE", "/api/me/friends/([^/]+)", true);

    private final String method;
    private final Pattern path;
    private final boolean requiresUser;

    ApiEndpoint(String method, String path, boolean requiresUser) {
        this.method = method;
        this.path = Pattern.compile(path);
        this.requiresUser = requiresUser;
    }

    String method() {
        return method;
    }

    Matcher matchPath(String requestPath) {
        return path.matcher(requestPath);
    }

    boolean requiresUser() {
        return requiresUser;
    }
}
