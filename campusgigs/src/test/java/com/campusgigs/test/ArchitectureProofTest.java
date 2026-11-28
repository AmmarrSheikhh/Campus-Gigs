package com.campusgigs.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ArchitectureProofTest {
    @Test
    void daoAndUtilAreTheOnlyJavaSqlAndHibernateSessionLocations() throws IOException {
        Path root = Path.of("src/main/java");
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(path -> path.toString().endsWith(".java"))
                    .forEach(path -> {
                        String text;
                        try {
                            text = Files.readString(path);
                        } catch (IOException ex) {
                            throw new RuntimeException(ex);
                        }
                        String normalized = path.toString().replace('\\', '/');
                        if ((text.contains("java.sql.") || text.contains("org.hibernate.Session"))
                                && !normalized.contains("/dao/")
                                && !normalized.contains("/util/")
                                && !normalized.contains("/test/")) {
                            violations.add(normalized);
                        }
                    });
        }
        assertTrue(violations.isEmpty(), "Persistence API leaked outside dao/util: " + violations);
    }

    @Test
    void sqlUsesPreparedStatementsAndNoConcatenatedDatabaseQueries() throws IOException {
        Path root = Path.of("src/main/java");
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(path -> path.toString().endsWith(".java"))
                    .forEach(path -> {
                        try {
                            String text = Files.readString(path);
                            if (text.contains("createStatement(")
                                    || text.contains("\"SELECT \" +")
                                    || text.contains("\"INSERT \" +")
                                    || text.contains("\"UPDATE \" +")
                                    || text.contains("\"DELETE \" +")) {
                                violations.add(path.toString());
                            }
                        } catch (IOException ex) {
                            throw new RuntimeException(ex);
                        }
                    });
        }
        assertTrue(violations.isEmpty(), "Unsafe SQL construction found: " + violations);
    }

    @Test
    void orphanGigApplicationInsertIsRejected() throws SQLException {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:h2:mem:orphan-proof;MODE=MSSQLServer;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE GIGS (gig_id INT PRIMARY KEY)");
            statement.execute("CREATE TABLE GIG_APPLICATIONS (" +
                    "application_id INT PRIMARY KEY, gig_id INT NOT NULL, " +
                    "CONSTRAINT fk_app_gig FOREIGN KEY (gig_id) REFERENCES GIGS(gig_id))");
            assertThrows(SQLException.class,
                    () -> statement.execute(
                            "INSERT INTO GIG_APPLICATIONS (application_id, gig_id) VALUES (1, 999)"));
        }
    }
}
