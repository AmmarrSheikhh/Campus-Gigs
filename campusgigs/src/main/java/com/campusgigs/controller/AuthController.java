package com.campusgigs.controller;

import com.campusgigs.controller.dto.AuthDtos.*;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import com.campusgigs.service.AuthService;
import com.campusgigs.service.PasswordResetService;
import io.javalin.Javalin;
import java.util.Map;

public final class AuthController {

    public record ApprovalRequest(String email, String password, String note) {}
    public record DecisionNote(String note) {}

    private static int sessionUser(io.javalin.http.Context ctx) {
        Integer id = ctx.sessionAttribute("userId");
        if (id == null) throw new SecurityException("Authentication required");
        return id;
    }

    /** The URL the browser used to reach us (proxy-aware). Only trusted for local or admin-built links. */
    private static String baseUrl(io.javalin.http.Context ctx) {
        String proto = ctx.header("X-Forwarded-Proto");
        String scheme = proto == null || proto.isBlank() ? ctx.scheme() : proto.split(",")[0].trim();
        return scheme + "://" + ctx.host();
    }

    public AuthController(Javalin app, AuthService auth, UserRepository users,
                          PasswordResetService resets) {
        app.post("/api/register", ctx -> {
            try {
                RegisterRequest req = ctx.bodyAsClass(RegisterRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                Map<String, String> profile = Map.of(
                        "department", req.department() == null ? "" : req.department(),
                        "campusBlock", req.campusBlock() == null ? "" : req.campusBlock());
                User user = auth.register(req.role(), req.fullName(), req.email(),
                        req.password(), profile);
                ctx.status(201).json(Map.of("userId", user.getUserId(),
                        "role", user.roleCode(), "dashboard", user.dashboardRoute()));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/login", ctx -> {
            try {
                LoginRequest req = ctx.bodyAsClass(LoginRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                User user = auth.login(req.email(), req.password());
                if (user == null) {
                    ctx.status(403).json(Map.of("error", "Invalid credentials or suspended account"));
                    return;
                }
                ctx.sessionAttribute("userId", user.getUserId());
                ctx.sessionAttribute("role", user.roleCode());
                ctx.json(Map.of("userId", user.getUserId(), "role", user.roleCode(),
                        "dashboard", user.dashboardRoute()));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/password-reset/request", ctx -> {
            try {
                PasswordResetRequest req = ctx.bodyAsClass(PasswordResetRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                ctx.status(202).json(resets.request(req.email(), baseUrl(ctx)));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        // Which forgot-password form to show: EMAIL (send a link) or ADMIN (choose a password for approval).
        app.get("/api/password-reset/mode", ctx -> {
            try {
                ctx.json(Map.of("mode", resets.mode(baseUrl(ctx))));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/password-reset/request-approval", ctx -> {
            try {
                ApprovalRequest req = ctx.bodyAsClass(ApprovalRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                ctx.status(202).json(resets.requestApproval(req.email(), req.password(), req.note(), baseUrl(ctx)));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.get("/api/admin/password-requests", ctx -> {
            try {
                ctx.json(resets.pendingApprovals());
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/password-requests/{id}/approve", ctx -> {
            try {
                ctx.json(resets.approve(sessionUser(ctx), Integer.parseInt(ctx.pathParam("id"))));
            } catch (NumberFormatException ex) {
                ErrorMapper.handle(ctx, new IllegalArgumentException("Invalid request"));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/password-requests/{id}/reject", ctx -> {
            try {
                DecisionNote req = ctx.bodyAsClass(DecisionNote.class);
                ctx.json(resets.reject(sessionUser(ctx), Integer.parseInt(ctx.pathParam("id")),
                        req == null ? null : req.note()));
            } catch (NumberFormatException ex) {
                ErrorMapper.handle(ctx, new IllegalArgumentException("Invalid request"));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        // Admin-assisted reset: works without email; the admin sends the link to the user themselves.
        app.post("/api/admin/users/{id}/reset-link", ctx -> {
            try {
                ctx.json(resets.issueForUser(Integer.parseInt(ctx.pathParam("id")), baseUrl(ctx)));
            } catch (NumberFormatException ex) {
                ErrorMapper.handle(ctx, new IllegalArgumentException("Invalid user"));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/password-reset/confirm", ctx -> {
            try {
                PasswordResetConfirmRequest req =
                        ctx.bodyAsClass(PasswordResetConfirmRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                auth.completePasswordReset(req.token(), req.password());
                ctx.status(204);
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/logout", ctx -> {
            ctx.req().getSession().invalidate();
            ctx.status(204);
        });
        app.get("/api/me", ctx -> {
            Integer userId = ctx.sessionAttribute("userId");
            if (userId == null) {
                ctx.status(403).json(Map.of("error", "Authentication required"));
                return;
            }
            User user = users.findById(userId);
            if (user == null || !user.isActive()) {
                ctx.status(403).json(Map.of("error", "Authentication required"));
                return;
            }
            ctx.json(Map.of(
                    "userId", user.getUserId(),
                    "fullName", user.getFullName(),
                    "email", user.getEmail(),
                    "role", user.roleCode(),
                    "dashboard", user.dashboardRoute(),
                    "tokenBalance", user.getTokenBalance()));
        });
    }
}
