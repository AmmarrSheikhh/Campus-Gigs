package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.PortfolioRepository;
import com.campusgigs.model.CompletedGig;
import com.campusgigs.model.PortfolioProject;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class PortfolioDAO implements PortfolioRepository {
    private static final String FIND_BY_FREELANCER = """
            SELECT project_id, freelancer_id, title, description, project_url, tech,
                   completed_on, created_at
            FROM PORTFOLIO_PROJECTS
            WHERE freelancer_id = ?
            ORDER BY completed_on DESC NULLS LAST, project_id DESC
            """;
    private static final String INSERT = """
            INSERT INTO PORTFOLIO_PROJECTS
                (freelancer_id, title, description, project_url, tech, completed_on)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
    private static final String UPDATE = """
            UPDATE PORTFOLIO_PROJECTS
            SET title = ?, description = ?, project_url = ?, tech = ?, completed_on = ?
            WHERE project_id = ? AND freelancer_id = ?
            """;
    private static final String DELETE = """
            DELETE FROM PORTFOLIO_PROJECTS WHERE project_id = ? AND freelancer_id = ?
            """;
    private static final String COMPLETED_GIGS = """
            SELECT gig_id, title, budget_tokens, created_at
            FROM GIGS
            WHERE assigned_freelancer_id = ? AND status = 'COMPLETED'
            ORDER BY created_at DESC, gig_id DESC
            """;

    private final Supplier<Connection> connections;

    public PortfolioDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public PortfolioDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public List<PortfolioProject> findByFreelancer(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_FREELANCER)) {
            statement.setInt(1, freelancerId);
            List<PortfolioProject> projects = new ArrayList<>();
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    Date completed = results.getDate("completed_on");
                    projects.add(new PortfolioProject(results.getInt("project_id"),
                            results.getInt("freelancer_id"), results.getString("title"),
                            results.getString("description"), results.getString("project_url"),
                            splitTech(results.getString("tech")),
                            completed == null ? null : completed.toLocalDate(),
                            results.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return projects;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load portfolio projects", ex);
        }
    }

    @Override
    public int create(int freelancerId, String title, String description, String projectUrl,
                      List<String> tech, LocalDate completedOn) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(INSERT,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, freelancerId);
            bindFields(statement, 2, title, description, projectUrl, tech, completedOn);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No project id was generated");
                return keys.getInt(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to save portfolio project", ex);
        }
    }

    @Override
    public boolean update(int projectId, int freelancerId, String title, String description,
                          String projectUrl, List<String> tech, LocalDate completedOn) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(UPDATE)) {
            bindFields(statement, 1, title, description, projectUrl, tech, completedOn);
            statement.setInt(6, projectId);
            statement.setInt(7, freelancerId);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update portfolio project", ex);
        }
    }

    @Override
    public boolean delete(int projectId, int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(DELETE)) {
            statement.setInt(1, projectId);
            statement.setInt(2, freelancerId);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to delete portfolio project", ex);
        }
    }

    @Override
    public List<CompletedGig> findCompletedGigs(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(COMPLETED_GIGS)) {
            statement.setInt(1, freelancerId);
            List<CompletedGig> gigs = new ArrayList<>();
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    gigs.add(new CompletedGig(results.getInt("gig_id"), results.getString("title"),
                            results.getBigDecimal("budget_tokens"),
                            results.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return gigs;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load completed gigs", ex);
        }
    }

    private static void bindFields(PreparedStatement statement, int first, String title,
                                   String description, String projectUrl, List<String> tech,
                                   LocalDate completedOn) throws SQLException {
        statement.setString(first, title);
        statement.setString(first + 1, description);
        statement.setString(first + 2, projectUrl);
        statement.setString(first + 3, tech == null || tech.isEmpty() ? null : String.join(",", tech));
        if (completedOn == null) statement.setNull(first + 4, Types.DATE);
        else statement.setDate(first + 4, Date.valueOf(completedOn));
    }

    private static List<String> splitTech(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
