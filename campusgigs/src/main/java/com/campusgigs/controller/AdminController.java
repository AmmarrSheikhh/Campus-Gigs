package com.campusgigs.controller;

import com.campusgigs.controller.dto.AuthDtos.StatusRequest;
import com.campusgigs.service.AdminService;
import io.javalin.Javalin;

public final class AdminController {
    public AdminController(Javalin app, AdminService admin) {
        app.get("/api/admin/users", ctx -> ctx.json(admin.listUsers()));
        app.patch("/api/admin/users/{id}/status", ctx -> {
            try {
                StatusRequest req = ctx.bodyAsClass(StatusRequest.class);
                admin.updateStatus(Integer.parseInt(ctx.pathParam("id")), req.status());
                ctx.status(204);
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
    }
}
