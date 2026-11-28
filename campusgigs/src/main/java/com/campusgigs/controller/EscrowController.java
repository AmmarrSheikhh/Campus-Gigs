package com.campusgigs.controller;

import com.campusgigs.service.LedgerService;
import io.javalin.Javalin;

public final class EscrowController {
    public EscrowController(Javalin app, LedgerService ledger) {
        app.get("/api/ledger/me", ctx -> {
            Integer userId = ctx.sessionAttribute("userId");
            if (userId == null) {
                ctx.status(403).json(java.util.Map.of("error", "Authentication required"));
                return;
            }
            ctx.json(ledger.forUser(userId));
        });
        app.get("/api/admin/ledger", ctx -> ctx.json(ledger.allChronological()));
    }
}
