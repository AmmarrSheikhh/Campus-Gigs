package com.campusgigs.test;

import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.dao.jdbc.PortfolioDAO;
import com.campusgigs.dao.jdbc.ReviewDAO;
import com.campusgigs.model.*;
import com.campusgigs.service.PortfolioService;
import com.campusgigs.service.PortfolioService.ProjectInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PortfolioServiceTest {
    private static final int FREELANCER = 7;
    private static final int CLIENT = 9;
    private static final int OTHER_CLIENT = 10;

    private String url;
    private UserRepository users;
    private GigRepository gigs;
    private PortfolioService service;

    @BeforeEach
    void setUp() throws SQLException {
        url = "jdbc:h2:mem:portfolio-" + UUID.randomUUID() + ";MODE=MSSQLServer;DB_CLOSE_DELAY=-1";
        try (Connection c = DriverManager.getConnection(url, "sa", "");
             Statement s = c.createStatement()) {
            s.execute("CREATE TABLE USERS (user_id INT PRIMARY KEY, full_name VARCHAR(100))");
            s.execute("CREATE TABLE FREELANCER_PROFILES (freelancer_id INT PRIMARY KEY, avg_rating DECIMAL(3,2))");
            s.execute("CREATE TABLE GIGS (gig_id INT PRIMARY KEY, title VARCHAR(160), budget_tokens DECIMAL(12,2), "
                    + "status VARCHAR(20), assigned_freelancer_id INT, created_at TIMESTAMP NOT NULL)");
            s.execute("CREATE TABLE PORTFOLIO_PROJECTS (project_id INT IDENTITY PRIMARY KEY, freelancer_id INT NOT NULL, "
                    + "title VARCHAR(120) NOT NULL, description VARCHAR(2000), project_url VARCHAR(300), "
                    + "tech VARCHAR(400), completed_on DATE, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL)");
            s.execute("CREATE TABLE REVIEWS (review_id INT IDENTITY PRIMARY KEY, gig_id INT NOT NULL UNIQUE, "
                    + "client_id INT NOT NULL, freelancer_id INT NOT NULL, rating INT NOT NULL, comment VARCHAR(1000), "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL)");
            s.execute("INSERT INTO USERS VALUES (9, 'Cal Client'), (10, 'Other Client')");
            s.execute("INSERT INTO FREELANCER_PROFILES VALUES (7, 0)");
            s.execute("INSERT INTO GIGS VALUES (1, 'Logo design', 50, 'COMPLETED', 7, '2026-01-01 10:00:00'), "
                    + "(2, 'Website', 200, 'COMPLETED', 7, '2026-01-02 10:00:00'), "
                    + "(3, 'Open gig', 30, 'OPEN', NULL, '2026-01-03 10:00:00')");
        }
        Supplier<Connection> connections = () -> {
            try {
                return DriverManager.getConnection(url, "sa", "");
            } catch (SQLException ex) {
                throw new IllegalStateException(ex);
            }
        };
        users = mock(UserRepository.class);
        gigs = mock(GigRepository.class);
        Freelancer freelancer = new Freelancer("Fay Lancer", "fay@campus.edu", "hash");
        freelancer.setBio("Designer");
        when(users.findById(FREELANCER)).thenReturn(freelancer);
        when(users.findById(CLIENT)).thenReturn(new Client("Cal Client", "cal@campus.edu", "hash", "", ""));
        when(users.findById(OTHER_CLIENT)).thenReturn(new Client("Other", "o@campus.edu", "hash", "", ""));
        when(gigs.findById(1)).thenReturn(Optional.of(gig(1, CLIENT, FREELANCER, GigStatus.COMPLETED)));
        when(gigs.findById(2)).thenReturn(Optional.of(gig(2, CLIENT, FREELANCER, GigStatus.COMPLETED)));
        when(gigs.findById(3)).thenReturn(Optional.of(gig(3, CLIENT, null, GigStatus.OPEN)));
        service = new PortfolioService(users, gigs, new PortfolioDAO(connections), new ReviewDAO(connections));
    }

    @Test
    void freelancerCanAddUpdateAndDeleteProjects() {
        int id = service.addProject(FREELANCER, new ProjectInput("  Club website ", "Built it",
                "https://example.com", List.of("React", " React", "CSS", ""), LocalDate.of(2025, 5, 1)));

        PortfolioProject saved = service.listProjects(FREELANCER).get(0);
        assertEquals("Club website", saved.title());
        assertEquals(List.of("React", "CSS"), saved.tech());
        assertEquals(LocalDate.of(2025, 5, 1), saved.completedOn());

        service.updateProject(FREELANCER, id, new ProjectInput("Club site v2", null, null, null, null));
        PortfolioProject updated = service.listProjects(FREELANCER).get(0);
        assertEquals("Club site v2", updated.title());
        assertNull(updated.projectUrl());
        assertEquals(List.of(), updated.tech());

        service.deleteProject(FREELANCER, id);
        assertTrue(service.listProjects(FREELANCER).isEmpty());
        assertThrows(NoSuchElementException.class, () -> service.deleteProject(FREELANCER, id));
    }

    @Test
    void projectValidationRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> service.addProject(FREELANCER,
                new ProjectInput(" ", null, null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.addProject(FREELANCER,
                new ProjectInput("X", null, "javascript:alert(1)", null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.addProject(FREELANCER,
                new ProjectInput("X", null, null, null, LocalDate.now().plusDays(2))));
        assertThrows(NoSuchElementException.class, () -> service.addProject(CLIENT,
                new ProjectInput("X", null, null, null, null)));
        assertThrows(NoSuchElementException.class, () -> service.updateProject(FREELANCER, 999,
                new ProjectInput("X", null, null, null, null)));
    }

    @Test
    void clientReviewsCompletedGigOnceAndShowcaseAveragesRatings() {
        service.review(CLIENT, 1, 5, "  Great work ");
        service.review(CLIENT, 2, 4, null);

        assertThrows(IllegalStateException.class, () -> service.review(CLIENT, 1, 3, "again"));
        assertThrows(IllegalStateException.class, () -> service.review(CLIENT, 3, 5, "not done"));
        assertThrows(SecurityException.class, () -> service.review(OTHER_CLIENT, 1, 5, "not mine"));
        assertThrows(IllegalArgumentException.class, () -> service.review(CLIENT, 2, 6, null));
        assertThrows(SecurityException.class, () -> service.review(FREELANCER, 1, 5, null));

        FreelancerShowcase showcase = service.showcase(FREELANCER);
        assertEquals(new BigDecimal("4.5"), showcase.rating());
        assertEquals(2, showcase.reviewCount());
        assertEquals("Great work", showcase.reviews().stream()
                .filter(r -> r.gigId() == 1).findFirst().orElseThrow().comment());
        assertTrue(showcase.reviews().stream().allMatch(r -> r.clientName() == null && r.clientId() == 0),
                "client identity must be hidden on the public profile");
        assertEquals(List.of(2, 1), showcase.completedGigs().stream().map(CompletedGig::gigId).toList());
        assertEquals(List.of(1, 2), service.reviewedGigIds(CLIENT).stream().sorted().toList());
    }

    @Test
    void showcaseWithoutReviewsHasNoRating() {
        FreelancerShowcase showcase = service.showcase(FREELANCER);
        assertNull(showcase.rating());
        assertEquals(0, showcase.reviewCount());
        assertEquals("Designer", showcase.bio());
    }

    private static GigSummary gig(int id, int clientId, Integer freelancerId, GigStatus status) {
        return new GigSummary(id, clientId, freelancerId, "Gig " + id, null, BigDecimal.TEN,
                LocalDateTime.now(), status, null, LocalDateTime.now(), List.of());
    }
}
