package com.campusgigs.controller;

import com.campusgigs.controller.dto.AuthDtos.AdminActivityView;
import com.campusgigs.controller.dto.AuthDtos.AdminUserView;
import com.campusgigs.controller.dto.AuthDtos.GigActivityView;
import com.campusgigs.controller.dto.AuthDtos.LedgerActivityView;
import com.campusgigs.controller.dto.AuthDtos.StatusRequest;
import com.campusgigs.model.LedgerEntry;
import com.campusgigs.service.AdminActivityService;
import com.campusgigs.service.AdminService;
import io.javalin.Javalin;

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
    }

    private static LedgerActivityView toLedgerActivity(LedgerEntry entry) {
        return new LedgerActivityView(entry.getId(), entry.getGigId(), entry.getEntryType(),
                entry.getAmount(), entry.getBalanceAfter(), entry.getCreatedAt());
    }
}
