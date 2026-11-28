package com.campusgigs.test;

import com.campusgigs.dao.hibernate.ApplicationDAO;
import com.campusgigs.dao.hibernate.GigDAO;
import com.campusgigs.dao.hibernate.UserDAO;
import com.campusgigs.dao.jdbc.EscrowTransactionDAO;
import com.campusgigs.model.Client;
import com.campusgigs.model.GigFilter;
import com.campusgigs.service.EscrowPaymentService;
import com.campusgigs.service.GigService;
import com.campusgigs.util.HibernateUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GigBrowsePerformanceTest {
    private static final String TEST_URL =
            "jdbc:h2:mem:test;MODE=MSSQLServer;DB_CLOSE_DELAY=-1";

    @Test
    void browsingFiveThousandOpenGigsReturnsPageUnderFiveHundredMilliseconds() throws Exception {
        HibernateUtil.getSessionFactory();
        Client client = new Client("Performance Client", UUID.randomUUID() + "@perf.test",
                "hash", "CS", "A");
        UserDAO users = new UserDAO();
        users.save(client);

        BigDecimal budget = BigDecimal.valueOf(
                100000 + Math.floorMod(UUID.randomUUID().hashCode(), 50000), 2);
        LocalDateTime deadline = LocalDateTime.now().plusDays(180).withNano(0);
        insertGigs(client.getUserId(), budget, deadline);

        GigService gigs = new GigService(users, new GigDAO(), new ApplicationDAO(),
                new EscrowPaymentService(new EscrowTransactionDAO(
                        GigBrowsePerformanceTest::openConnection)));
        GigFilter filter = new GigFilter(null, budget, budget, deadline);
        gigs.browse(filter, 1, 25);

        long start = System.nanoTime();
        GigService.GigPage result = gigs.browse(filter, 1, 25);
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        assertTrue(result.totalItems() >= 5000);
        assertTrue(result.items().size() <= 25);
        assertTrue(elapsedMillis < 500,
                "Browsing 5,000+ gigs took " + elapsedMillis + " ms");
    }

    private static void insertGigs(int clientId, BigDecimal budget, LocalDateTime deadline)
            throws Exception {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO GIGS (client_id, title, description, budget_tokens, "
                             + "deadline, status, created_at) "
                             + "VALUES (?, ?, ?, ?, ?, 'OPEN', CURRENT_TIMESTAMP)")) {
            connection.setAutoCommit(false);
            for (int i = 0; i < 5000; i++) {
                statement.setInt(1, clientId);
                statement.setString(2, "Performance fixture " + UUID.randomUUID() + "-" + i);
                statement.setString(3, "Benchmark data");
                statement.setBigDecimal(4, budget);
                statement.setObject(5, deadline);
                statement.addBatch();
            }
            statement.executeBatch();
            connection.commit();
        }
    }

    private static Connection openConnection() {
        try {
            return DriverManager.getConnection(TEST_URL, "sa", "");
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to connect to the H2 performance database", ex);
        }
    }
}
