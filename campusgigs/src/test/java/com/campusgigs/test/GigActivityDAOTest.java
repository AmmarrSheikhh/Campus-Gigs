package com.campusgigs.test;

import com.campusgigs.dao.jdbc.GigActivityDAO;
import com.campusgigs.model.GigActivity;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GigActivityDAOTest {
    @Test
    void findsUserGigsAsClientOrFreelancerInNewestFirstOrder() throws Exception {
        String url = "jdbc:h2:mem:gig-activity;MODE=MSSQLServer;DB_CLOSE_DELAY=-1";
        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE GIGS (gig_id INT PRIMARY KEY, client_id INT NOT NULL, "
                    + "assigned_freelancer_id INT, title VARCHAR(160), status VARCHAR(20), "
                    + "created_at TIMESTAMP NOT NULL)");
            statement.execute("INSERT INTO GIGS VALUES "
                    + "(1, 7, NULL, 'Client gig', 'OPEN', '2025-01-01 10:00:00'), "
                    + "(2, 8, 7, 'Freelancer gig', 'COMPLETED', '2025-01-02 10:00:00'), "
                    + "(3, 8, 9, 'Other gig', 'OPEN', '2025-01-03 10:00:00')");
        }

        GigActivityDAO dao = new GigActivityDAO(() -> connect(url));
        List<GigActivity> activities = dao.findByUser(7);

        assertEquals(List.of(2, 1), activities.stream().map(GigActivity::gigId).toList());
        assertEquals(LocalDateTime.of(2025, 1, 2, 10, 0), activities.get(0).createdAt());
    }

    @Test
    void reportsDatabaseReadFailures() {
        String url = "jdbc:h2:mem:gig-activity-missing;MODE=MSSQLServer";
        GigActivityDAO dao = new GigActivityDAO(() -> connect(url));

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> dao.findByUser(1));
        assertEquals("Unable to load gig activity", error.getMessage());
    }

    private static Connection connect(String url) {
        try {
            return DriverManager.getConnection(url, "sa", "");
        } catch (java.sql.SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
