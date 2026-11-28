package com.campusgigs.test;

import com.campusgigs.dao.hibernate.ApplicationDAO;
import com.campusgigs.dao.hibernate.GigDAO;
import com.campusgigs.dao.hibernate.SkillDAO;
import com.campusgigs.dao.hibernate.UserDAO;
import com.campusgigs.dao.jdbc.EscrowTransactionDAO;
import com.campusgigs.model.*;
import com.campusgigs.service.EscrowPaymentService;
import com.campusgigs.service.GigService;
import com.campusgigs.service.dispute.ResolutionStrategyRegistry;
import com.campusgigs.util.HibernateUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GigWorkflowIntegrationTest {
    private static final String TEST_URL =
            "jdbc:h2:mem:test;MODE=MSSQLServer;DB_CLOSE_DELAY=-1";

    private final UserDAO users = new UserDAO();
    private final GigDAO gigDAO = new GigDAO();
    private final ApplicationDAO applicationDAO = new ApplicationDAO();
    private Client client;
    private Freelancer firstFreelancer;
    private Freelancer secondFreelancer;
    private GigService gigs;

    @BeforeEach
    void setUp() {
        HibernateUtil.getSessionFactory();
        String suffix = UUID.randomUUID().toString();
        client = new Client("Workflow Client", suffix + "@client.test", "hash", "CS", "A");
        firstFreelancer = new Freelancer("First Freelancer", suffix + "@first.test", "hash");
        secondFreelancer = new Freelancer("Second Freelancer", suffix + "@second.test", "hash");
        users.save(client);
        users.save(firstFreelancer);
        users.save(secondFreelancer);
        EscrowPaymentService escrow = new EscrowPaymentService(new EscrowTransactionDAO(
                GigWorkflowIntegrationTest::openConnection, new ResolutionStrategyRegistry()));
        gigs = new GigService(users, gigDAO, applicationDAO, escrow);
    }

    @Test
    void clientFreelancerWorkflowEscrowsPaysAndClosesApplicationsAtomically() throws Exception {
        Skill skill = new SkillDAO().findOrCreate("workflow-" + UUID.randomUUID());
        int gigId = gigs.create(new CreateGigCommand(client.getUserId(), "Build prototype",
                "A small project", new BigDecimal("250.00"), LocalDateTime.now().plusDays(5),
                List.of(skill.getSkillId())));
        gigs.update(gigId, client.getUserId(), new GigUpdateCommand("Build prototype v2",
                "Updated project details", LocalDateTime.now().plusDays(5),
                List.of(skill.getSkillId())));
        assertEquals(new BigDecimal("750.00"), balance(client.getUserId()));
        GigService.GigPage matching = gigs.browse(new GigFilter(skill.getSkillId(),
                new BigDecimal("200.00"), new BigDecimal("300.00"),
                LocalDateTime.now().plusDays(6)), 1, 10);
        assertTrue(matching.items().stream().anyMatch(gig -> gig.gigId() == gigId));
        assertTrue(gigs.browse(new GigFilter(skill.getSkillId() + 100000,
                null, null, null), 1, 10).items().isEmpty());

        gigs.apply(gigId, firstFreelancer.getUserId(), "I can complete this.", new BigDecimal("200.00"));
        gigs.apply(gigId, secondFreelancer.getUserId(), "I have relevant experience.", null);
        assertTrue(gigs.mine(firstFreelancer.getUserId()).stream()
                .anyMatch(gig -> gig.gigId() == gigId));
        assertThrows(IllegalStateException.class, () -> gigs.apply(gigId,
                firstFreelancer.getUserId(), "Duplicate", null));
        assertEquals(2, gigs.applicationsFor(gigId, client.getUserId()).size());

        List<ApplicationSummary> applications =
                gigs.applicationsFor(gigId, client.getUserId());
        ApplicationSummary selected = applications.get(0);
        gigs.hire(gigId, client.getUserId(), selected.applicationId());
        GigSummary hired = gigs.get(gigId);
        assertEquals(GigStatus.IN_PROGRESS, hired.status());
        assertEquals(selected.freelancerId(), hired.assignedFreelancerId());
        assertEquals(ApplicationStatus.ACCEPTED,
                applicationDAO.findById(selected.applicationId()).orElseThrow().status());
        ApplicationSummary rejected = applications.get(1);
        assertEquals(ApplicationStatus.REJECTED,
                applicationDAO.findById(rejected.applicationId()).orElseThrow().status());

        gigs.submit(gigId, selected.freelancerId(), "Files are ready.");
        assertEquals(GigStatus.SUBMITTED, gigs.get(gigId).status());
        gigs.approve(gigId, client.getUserId());
        assertEquals(GigStatus.COMPLETED, gigs.get(gigId).status());
        assertEquals(new BigDecimal("750.00"), balance(client.getUserId()));
        assertEquals(new BigDecimal("1250.00"), balance(selected.freelancerId()));
    }

    @Test
    void cancellingOpenGigRefundsClientAndMakesGigTerminal() throws Exception {
        int gigId = gigs.create(new CreateGigCommand(client.getUserId(), "Cancel me",
                "Refund test", new BigDecimal("125.00"), LocalDateTime.now().plusDays(2),
                List.of()));

        gigs.cancel(gigId, client.getUserId());

        assertEquals(GigStatus.CANCELLED, gigs.get(gigId).status());
        assertEquals(new BigDecimal("1000.00"), balance(client.getUserId()));
        assertThrows(IllegalStateException.class, () -> gigs.cancel(gigId, client.getUserId()));
    }

    private static Connection openConnection() {
        try {
            return DriverManager.getConnection(TEST_URL, "sa", "");
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to connect to the H2 workflow database", ex);
        }
    }

    private static BigDecimal balance(int userId) throws Exception {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT token_balance FROM USERS WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getBigDecimal(1);
            }
        }
    }
}
