package com.campusgigs.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates the JDBC-managed support tables (password reset tokens, portfolio, reviews,
 * notifications, hire requests, task board) if they are missing, so a forgotten migration
 * cannot break those features. Every statement is CREATE ... IF NOT EXISTS, so it is safe
 * to run on every startup. Hibernate-managed core tables still come from schema-postgres.sql.
 */
public final class SchemaBootstrap {
    private static final Logger LOGGER = LoggerFactory.getLogger(SchemaBootstrap.class);
    private static final String RESOURCE = "/db/support-tables.sql";

    private SchemaBootstrap() {}

    public static void ensureSupportTables(String databaseUrl, Supplier<Connection> connections) {
        if (databaseUrl == null || !databaseUrl.startsWith("jdbc:postgresql:")) {
            return; // the bundled DDL is PostgreSQL syntax
        }
        List<String> statements;
        try {
            statements = statements();
        } catch (IOException ex) {
            LOGGER.warn("Unable to read {}; support tables were not checked", RESOURCE, ex);
            return;
        }
        try (Connection connection = connections.get()) {
            for (String sql : statements) {
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.execute();
                }
            }
            LOGGER.info("Support tables are present ({} statements checked)", statements.size());
        } catch (SQLException | RuntimeException ex) {
            LOGGER.warn("Could not create support tables automatically. Run sql/migrations manually.", ex);
        }
    }

    static List<String> statements() throws IOException {
        try (InputStream in = SchemaBootstrap.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IOException(RESOURCE + " is missing from the classpath");
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String withoutComments = script.lines()
                    .filter(line -> !line.trim().startsWith("--"))
                    .reduce("", (a, b) -> a + b + "\n");
            return Arrays.stream(withoutComments.split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
    }
}
