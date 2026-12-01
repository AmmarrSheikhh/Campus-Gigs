package com.campusgigs.controller;

import com.campusgigs.service.MessageService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;

/** Chat endpoints, shared by clients, freelancers and administrators. */
public final class MessageController {
    public record MessageRequest(String body) {}

    public MessageController(Javalin app, MessageService messages) {
        app.get("/api/messages/conversations", ctx -> handle(ctx,
                () -> ctx.json(messages.conversations(userId(ctx)))));
        app.get("/api/messages/contacts", ctx -> handle(ctx,
                () -> ctx.json(messages.contacts(userId(ctx)))));
        app.get("/api/messages/unread", ctx -> handle(ctx,
                () -> ctx.json(Map.of("unread", messages.unread(userId(ctx))))));
        app.get("/api/messages/with/{userId}", ctx -> handle(ctx,
                () -> ctx.json(messages.thread(userId(ctx), pathId(ctx)))));
        app.post("/api/messages/with/{userId}", ctx -> handle(ctx, () -> {
            MessageRequest req = ctx.bodyAsClass(MessageRequest.class);
            ctx.status(201).json(messages.send(userId(ctx), pathId(ctx), req == null ? null : req.body()));
        }));
    }

    private static void handle(Context ctx, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            ErrorMapper.handle(ctx, ex);
        }
    }

    private static int userId(Context ctx) {
        Integer id = ctx.sessionAttribute("userId");
        if (id == null) throw new SecurityException("Authentication required");
        return id;
    }

    private static int pathId(Context ctx) {
        try {
            return Integer.parseInt(ctx.pathParam("userId"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid user");
        }
    }
}
