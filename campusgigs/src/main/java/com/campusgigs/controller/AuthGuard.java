package com.campusgigs.controller;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;

public final class AuthGuard {
    public static void register(Javalin app, UserRepository users) {
        app.before(ctx -> {
            if (!ctx.path().startsWith("/api/")) return;
            if ("POST".equals(ctx.method().name())
                    && ("/api/register".equals(ctx.path()) || "/api/login".equals(ctx.path())
                    || "/api/logout".equals(ctx.path())
                    || "/api/password-reset/request".equals(ctx.path())
                    || "/api/password-reset/confirm".equals(ctx.path())
                    || "/api/password-reset/request-approval".equals(ctx.path()))) {
                return;
            }
            // Signed-out users need to know which forgot-password form to show.
            if ("GET".equals(ctx.method().name()) && "/api/password-reset/mode".equals(ctx.path())) {
                return;
            }

            Integer userId = ctx.sessionAttribute("userId");
            String sessionRole = ctx.sessionAttribute("role");
            User user = userId == null ? null : users.findById(userId);
            if (user == null || !user.isActive() || !user.roleCode().equals(sessionRole)) {
                deny(ctx, "Authentication required");
                return;
            }

            String path = ctx.path();
            String requiredRole = path.startsWith("/api/admin/") ? "ADMINISTRATOR"
                    : path.startsWith("/api/freelancer/") ? "FREELANCER"
                    : path.startsWith("/api/client/") ? "CLIENT" : null;
            if (requiredRole != null && !requiredRole.equals(user.roleCode())) {
                deny(ctx, requiredRole.toLowerCase(java.util.Locale.ROOT) + " access required");
            }
        });
    }

    private static void deny(Context ctx, String message) {
        ctx.status(403).json(Map.of("error", message));
        ctx.skipRemainingHandlers();
    }
}
