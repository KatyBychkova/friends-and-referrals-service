package ru.mephi.hackathon.friends.db;

import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {
    private final Path path;
    private final SQLiteDataSource dataSource;

    public Database(Path path) {
        this.path = path.toAbsolutePath().normalize();
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        dataSource = new SQLiteDataSource(config);
        dataSource.setUrl("jdbc:sqlite:" + this.path);
    }

    public Connection open() throws SQLException {
        return dataSource.getConnection();
    }

    public void initialize() throws IOException, SQLException {
        Files.createDirectories(path.getParent());
        String schema;
        try (InputStream stream = Database.class.getResourceAsStream("/db/schema.sql")) {
            if (stream == null) {
                throw new IOException("Не найден ресурс /db/schema.sql");
            }
            schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate(schema);
                connection.commit();
            } catch (SQLException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }
}
