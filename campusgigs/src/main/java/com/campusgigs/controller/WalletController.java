package com.campusgigs.controller;

import com.campusgigs.service.WalletService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.math.BigDecimal;
import java.util.Map;

/** Token purchases (clients) and wallet management (administrators). */
public final class WalletController {
    public record PurchaseRequest(BigDecimal amount, String paymentMethod, String paymentReference, String note) {}
    public record AdjustRequest(BigDecimal amount, String reason) {}
    public record DecisionRequest(String note) {}

    public WalletController(Javalin app, WalletService wallets) {
        app.get("/api/client/token-purchase", ctx -> handle(ctx, () -> ctx.json(Map.of(
                "info", wallets.purchaseInfo(), "requests", wallets.myRequests(userId(ctx))))));
        app.post("/api/client/token-requests", ctx -> handle(ctx, () -> {
            PurchaseRequest req = ctx.bodyAsClass(PurchaseRequest.class);
            if (req == null) throw new IllegalArgumentException("Request body is required");
            int id = wallets.requestTokens(userId(ctx), req.amount(), req.paymentMethod(),
                    req.paymentReference(), req.note());
            ctx.status(201).json(Map.of("requestId", id));
        }));

        app.get("/api/admin/wallets", ctx -> handle(ctx,
                () -> ctx.json(wallets.wallets(ctx.queryParam("role"), ctx.queryParam("q")))));
        app.get("/api/admin/wallets/{userId}", ctx -> handle(ctx,
                () -> ctx.json(wallets.details(id(ctx, "userId")))));
        app.post("/api/admin/wallets/{userId}/adjust", ctx -> handle(ctx, () -> {
            AdjustRequest req = ctx.bodyAsClass(AdjustRequest.class);
            if (req == null) throw new IllegalArgumentException("Request body is required");
            ctx.json(Map.of("balance", wallets.adjust(userId(ctx), id(ctx, "userId"), req.amount(), req.reason())));
        }));
        app.get("/api/admin/token-requests", ctx -> handle(ctx,
                () -> ctx.json(wallets.requests(ctx.queryParam("status")))));
        app.post("/api/admin/token-requests/{id}/approve", ctx -> handle(ctx, () -> {
            DecisionRequest req = ctx.bodyAsClass(DecisionRequest.class);
            ctx.json(wallets.approve(userId(ctx), id(ctx, "id"), req == null ? null : req.note()));
        }));
        app.post("/api/admin/token-requests/{id}/reject", ctx -> handle(ctx, () -> {
            DecisionRequest req = ctx.bodyAsClass(DecisionRequest.class);
            ctx.json(wallets.reject(userId(ctx), id(ctx, "id"), req == null ? null : req.note()));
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
