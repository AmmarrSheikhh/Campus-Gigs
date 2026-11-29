
package com.campusgigs.util;

import java.sql.*;

public final class JDBCConnectionManager {

    /** Local PostgreSQL default; override with CAMPUS_GIGS_DB_URL. */
    public static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/campusgigs";

    private JDBCConnectionManager() {}

    public static Connection getConnection() throws SQLException {

        String url = System.getenv().getOrDefault("CAMPUS_GIGS_DB_URL", DEFAULT_URL);

        String user = System.getenv().getOrDefault(
                "CAMPUS_GIGS_DB_USER", "campusgigs"
        );

        String password = System.getenv().getOrDefault(
                "CAMPUS_GIGS_DB_PASSWORD", ""
        );

        return DriverManager.getConnection(url, user, password);
    }

    public static Connection getUncheckedConnection() {
        try {
            return getConnection();
        } catch (SQLException ex) {
            throw new RuntimeException("Unable to open JDBC connection", ex);
        }
    }
}
