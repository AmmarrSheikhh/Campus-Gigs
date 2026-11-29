package com.campusgigs.controller;

import com.campusgigs.service.NotificationService;
import io.javalin.Javalin;

public final class NotificationController {
    public NotificationController(Javalin app, NotificationService notifications) {
        app.get("/api/notifications", ctx -> {
            try {
                ctx.json(notifications.inbox(userId(ctx)));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/notifications/read", ctx -> {
            try {
                notifications.markAllRead(userId(ctx));
                ctx.status(204);
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
    }

    private static int userId(io.javalin.http.Context ctx) {
        Integer id = ctx.sessionAttribute("userId");
        if (id == null) throw new SecurityException("Authentication required");
        return id;
    }
}
