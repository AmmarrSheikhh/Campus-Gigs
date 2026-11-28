package com.campusgigs.test;

import com.campusgigs.controller.AuthGuard;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.Client;
import com.campusgigs.model.User;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthGuardTest {
    @Test
    void rejectsNonAdminAndSuspendedUsersFromAdminRoutes() throws Exception {
        Client client = new Client("Client", "client@example.com", "hash", "CS", "A");
        Administrator suspendedAdmin = new Administrator(
                "Admin", "admin@example.com", "hash", "ADMIN-001");
        suspendedAdmin.setAccountStatus("SUSPENDED");
        UserRepository users = users(Map.of(1, client, 2, suspendedAdmin));

        Javalin app = createTestApp(users);
        try {
            int port = app.jettyServer().port();
            assertForbidden(port, 1, "CLIENT");
            assertForbidden(port, 2, "ADMINISTRATOR");
        } finally {
            app.stop();
        }
    }

    @Test
    void permitsActiveAdminAndRejectsMissingSession() throws Exception {
        Administrator admin = new Administrator(
                "Admin", "admin@example.com", "hash", "ADMIN-001");
        UserRepository users = users(Map.of(3, admin));

        Javalin app = createTestApp(users);
        try {
            int port = app.jettyServer().port();
            HttpResponse<String> allowed = request(port, 3, "ADMINISTRATOR");
            HttpResponse<String> missing = request(port, null, null);
            assertEquals(200, allowed.statusCode());
            assertEquals(403, missing.statusCode());
        } finally {
            app.stop();
        }
    }

    private static Javalin createTestApp(UserRepository users) {
        Javalin app = Javalin.create();
        app.before(ctx -> {
            String id = ctx.header("X-Test-User");
            String role = ctx.header("X-Test-Role");
            if (id != null && role != null) {
                ctx.sessionAttribute("userId", Integer.parseInt(id));
                ctx.sessionAttribute("role", role);
            }
        });
        AuthGuard.register(app, users);
        app.get("/api/admin/users", ctx -> ctx.result("allowed"));
        app.start(0);
        return app;
    }

    private static void assertForbidden(int port, int userId, String role) throws Exception {
        assertEquals(403, request(port, userId, role).statusCode());
    }

    private static HttpResponse<String> request(int port, Integer userId, String role)
            throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/admin/users")).GET();
        if (userId != null) {
            request.header("X-Test-User", Integer.toString(userId));
            request.header("X-Test-Role", role);
        }
        return HttpClient.newHttpClient().send(request.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static UserRepository users(Map<Integer, User> users) {
        return new UserRepository() {
            @Override public void save(User user) {}
            @Override public User findByEmail(String email) { return null; }
            @Override public User findById(int id) { return users.get(id); }
            @Override public List<User> findAll() { return List.copyOf(users.values()); }
            @Override public void updateProfile(User user) {}
            @Override public void updateStatus(int id, String status) {}
        };
    }
}
