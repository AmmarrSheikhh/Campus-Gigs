
package com.campusgigs.util;

import java.sql.*;

public final class JDBCConnectionManager {

    private JDBCConnectionManager() {}

    public static Connection getConnection() throws SQLException {

        String url = System.getenv().getOrDefault(
                "CAMPUS_GIGS_DB_URL",
                "jdbc:mysql://localhost:3306/campus_gigs?useSSL=false&serverTimezone=UTC"
        );

        String user = System.getenv().getOrDefault(
                "CAMPUS_GIGS_DB_USER", "root"
        );

        String password = System.getenv().getOrDefault(
                "CAMPUS_GIGS_DB_PASSWORD", ""
        );

        return DriverManager.getConnection(url, user, password);
    }
}
