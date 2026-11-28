
package com.campusgigs.util;

import java.sql.*;

public final class JDBCConnectionManager {

    private JDBCConnectionManager() {}

    public static Connection getConnection() throws SQLException {

        String url = System.getenv().getOrDefault(
                "CAMPUS_GIGS_DB_URL",
                "jdbc:sqlserver://localhost:1433;databaseName=CampusGigs;encrypt=true;trustServerCertificate=true"
        );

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
