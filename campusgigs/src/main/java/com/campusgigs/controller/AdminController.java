package com.campusgigs.controller;

import com.campusgigs.controller.dto.AuthDtos.AdminActivityView;
import com.campusgigs.controller.dto.AuthDtos.AdminUserView;
import com.campusgigs.controller.dto.AuthDtos.GigActivityView;
import com.campusgigs.controller.dto.AuthDtos.LedgerActivityView;
import com.campusgigs.controller.dto.AuthDtos.StatusRequest;
import com.campusgigs.model.LedgerEntry;
import com.campusgigs.service.AdminActivityService;
import com.campusgigs.service.AdminService;
import com.campusgigs.service.TransactionAdminService;
import io.javalin.Javalin;
import java.util.Map;

public final class AdminController {
    public AdminController(Javalin app, AdminService admin, AdminActivityService activity) {
        app.get("/api/admin/users", ctx -> {
            try {
                ctx.json(admin.listUsers().stream()
                        .map(user -> new AdminUserView(
                                user.getUserId(), user.getFullName(), user.getEmail(),
                                user.roleCode(), user.getAccountStatus(), user.getTokenBalance(),
                                user.getCreatedAt()))
                        .toList());
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.get("/api/admin/users/{id}/activity", ctx -> {
            try {
                var history = activity.forUser(Integer.parseInt(ctx.pathParam("id")));
                ctx.json(new AdminActivityView(
                        history.gigs().stream()
                                .map(gig -> new GigActivityView(gig.gigId(), gig.title(),
                                        gig.status(), gig.createdAt()))
                                .toList(),
                        history.transactions().stream()
                                .map(AdminController::toLedgerActivity)
                                .toList()));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.patch("/api/admin/users/{id}/status", ctx -> {
            try {
                StatusRequest req = ctx.bodyAsClass(StatusRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                admin.updateStatus(Integer.parseInt(ctx.pathParam("id")), req.status());
                ctx.status(204);
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.delete("/api/admin/users/{id}", ctx -> {
            try {
                Integer adminId = ctx.sessionAttribute("userId");
                if (adminId == null) throw new SecurityException("Authentication required");
                var outcome = admin.deleteUser(adminId, Integer.parseInt(ctx.pathParam("id")));
                ctx.json(Map.of("outcome", outcome.name()));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.get("/api/admin/gigs", ctx -> {
            try {
                ctx.json(admin.listGigs(ctx.queryParam("scope"), ctx.queryParam("q")));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/gigs/{id}/remove", ctx -> {
            try {
                RemoveGigRequest req = ctx.bodyAsClass(RemoveGigRequest.class);
                ctx.json(admin.removeGig(Integer.parseInt(ctx.pathParam("id")),
                        req == null ? null : req.reason()));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
    }

    public record RemoveGigRequest(String reason) {}
    public record TransactionStatusRequest(String status, String reason) {}

    /** Admin Transactions screen: escrow payments, their details, and status changes. */
    public static void registerTransactions(Javalin app, TransactionAdminService transactions) {
        app.get("/api/admin/transactions", ctx -> {
            try {
                ctx.json(transactions.list(ctx.queryParam("status"), ctx.queryParam("q")));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.get("/api/admin/transactions/{id}", ctx -> {
            try {
                ctx.json(transactions.details(Integer.parseInt(ctx.pathParam("id"))));
            } catch (NumberFormatException ex) {
                ErrorMapper.handle(ctx, new IllegalArgumentException("Invalid transaction id"));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/transactions/{id}/status", ctx -> {
            try {
                Integer adminId = ctx.sessionAttribute("userId");
                if (adminId == null) throw new SecurityException("Authentication required");
                TransactionStatusRequest req = ctx.bodyAsClass(TransactionStatusRequest.class);
                if (req == null) throw new IllegalArgumentException("Choose the new status");
                ctx.json(transactions.changeStatus(Integer.parseInt(ctx.pathParam("id")), adminId,
                        req.status(), req.reason()));
            } catch (NumberFormatException ex) {
                ErrorMapper.handle(ctx, new IllegalArgumentException("Invalid transaction id"));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
    }

    private static LedgerActivityView toLedgerActivity(LedgerEntry entry) {
        return new LedgerActivityView(entry.getId(), entry.getGigId(), entry.getEntryType(),
                entry.getAmount(), entry.getBalanceAfter(), entry.getCreatedAt());
    }
}
