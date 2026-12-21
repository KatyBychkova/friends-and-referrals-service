package ru.mephi.hackathon.friends;

import com.sun.net.httpserver.HttpServer;
import ru.mephi.hackathon.friends.db.Database;
import ru.mephi.hackathon.friends.friends.FriendshipHandler;
import ru.mephi.hackathon.friends.friends.FriendshipRepository;
import ru.mephi.hackathon.friends.http.ApiEndpoint;
import ru.mephi.hackathon.friends.http.ApiHandler;
import ru.mephi.hackathon.friends.http.ApiRouter;
import ru.mephi.hackathon.friends.requests.FriendRequestHandler;
import ru.mephi.hackathon.friends.users.UserHandler;
import ru.mephi.hackathon.friends.users.UserRepository;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws IOException, SQLException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        Path databasePath = Path.of(System.getenv().getOrDefault("DB_PATH", "data/friends.sqlite"));

        Database database = new Database(databasePath);
        database.initialize();

        HttpServer server = createServer(port, database);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(1), "http-shutdown"));
        server.start();
        System.out.printf("HTTP http://127.0.0.1:%d%n", server.getAddress().getPort());
    }

    static HttpServer createServer(int port, Database database) throws IOException {
        UserHandler users = new UserHandler(database);
        FriendshipRepository friendshipRepository = new FriendshipRepository();
        FriendRequestHandler requests = new FriendRequestHandler(database, new UserRepository(), friendshipRepository);
        FriendshipHandler friends = new FriendshipHandler(database, friendshipRepository);
        return createServer(port, database, Map.of(
                ApiEndpoint.REGISTER_USER, users::register,
                ApiEndpoint.GET_REFERRAL_CODE, users::code,
                ApiEndpoint.GET_INVITED_USERS, users::invited,
                ApiEndpoint.SEND_FRIEND_REQUEST, requests::send,
                ApiEndpoint.GET_INCOMING_REQUESTS, requests::incoming,
                ApiEndpoint.ACCEPT_FRIEND_REQUEST, requests::accept,
                ApiEndpoint.REJECT_FRIEND_REQUEST, requests::reject,
                ApiEndpoint.GET_FRIENDS, friends::list,
                ApiEndpoint.DELETE_FRIEND, friends::remove));
    }

    static HttpServer createServer(int port, Database database, Map<ApiEndpoint, ApiHandler> handlers)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", new ApiRouter(database, new UserRepository(), handlers));
        return server;
    }
}
