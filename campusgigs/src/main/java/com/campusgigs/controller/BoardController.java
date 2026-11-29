package com.campusgigs.controller;

import com.campusgigs.service.BoardService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;

public final class BoardController {
    public record CardRequest(String title, String status) {}

    public BoardController(Javalin app, BoardService boards) {
        app.get("/api/gigs/{gigId}/contract", ctx -> handle(ctx,
                () -> ctx.json(boards.contract(id(ctx, "gigId"), userId(ctx)))));
        app.get("/api/gigs/{gigId}/board", ctx -> handle(ctx,
                () -> ctx.json(boards.board(id(ctx, "gigId"), userId(ctx)))));
        app.post("/api/gigs/{gigId}/board/cards", ctx -> handle(ctx, () -> {
            CardRequest req = ctx.bodyAsClass(CardRequest.class);
            int cardId = boards.addCard(id(ctx, "gigId"), userId(ctx), req == null ? null : req.title());
            ctx.status(201).json(Map.of("cardId", cardId));
        }));
        app.patch("/api/gigs/{gigId}/board/cards/{cardId}", ctx -> handle(ctx, () -> {
            CardRequest req = ctx.bodyAsClass(CardRequest.class);
            boards.moveCard(id(ctx, "gigId"), id(ctx, "cardId"), userId(ctx), req == null ? null : req.status());
            ctx.status(204);
        }));
        app.delete("/api/gigs/{gigId}/board/cards/{cardId}", ctx -> handle(ctx, () -> {
            boards.removeCard(id(ctx, "gigId"), id(ctx, "cardId"), userId(ctx));
            ctx.status(204);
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

    private static int id(Context ctx, String name) {
        try {
            return Integer.parseInt(ctx.pathParam(name));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid " + name);
        }
    }
}
