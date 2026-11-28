package com.campusgigs.controller;

import io.javalin.Javalin;

public final class AuthGuard {
    public static void register(Javalin app) {
        app.before("/api/admin/*", ctx -> {
            String role = ctx.sessionAttribute("role");
            if (!"ADMINISTRATOR".equals(role)) {
                ctx.status(403).json(java.util.Map.of("error", "Administrator access required"));
            }
        });
        app.before("/api/freelancer/*", ctx -> {
            Integer userId = ctx.sessionAttribute("userId");
            String role = ctx.sessionAttribute("role");
            if (userId == null || !"FREELANCER".equals(role)) {
                ctx.status(403).json(java.util.Map.of("error", "Freelancer access required"));
            }
        });
    }
}
