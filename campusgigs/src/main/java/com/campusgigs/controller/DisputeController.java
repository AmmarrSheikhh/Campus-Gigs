package com.campusgigs.controller;

import com.campusgigs.service.DisputeCenterService;
import com.campusgigs.service.DisputeService;
import com.campusgigs.service.SnapshotService;
import com.campusgigs.dao.DisputeRepository;
import io.javalin.Javalin;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class DisputeController {
    public record DisputeRequest(String reason) {}
    public record ResolutionRequest(String type, BigDecimal freelancerPercent, String notes) {}

    public record EscalationRequest(String note) {}

    public DisputeController(Javalin app, DisputeService disputes,
                             SnapshotService snapshots, DisputeRepository disputeRead,
                             DisputeCenterService center) {
        app.get("/api/admin/disputes", ctx -> ctx.json(disputeRead.findOpen()));
        app.post("/api/gigs/{id}/dispute", ctx -> {
            try {
                Integer userId = ctx.sessionAttribute("userId");
                if (userId == null) {
                    ctx.status(403).json(Map.of("error", "Authentication required"));
                    return;
                }
                DisputeRequest request = ctx.bodyAsClass(DisputeRequest.class);
                center.open(Integer.parseInt(ctx.pathParam("id")), userId,
                        request == null ? null : request.reason());
                ctx.status(201).json(Map.of("status", "OPEN"));
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.get("/api/disputes/mine", ctx -> {
            try {
                Integer userId = ctx.sessionAttribute("userId");
                if (userId == null) throw new SecurityException("Authentication required");
                ctx.json(center.mine(userId));
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/disputes/{id}/request-resolution", ctx -> {
            try {
                Integer userId = ctx.sessionAttribute("userId");
                if (userId == null) throw new SecurityException("Authentication required");
                EscalationRequest request = ctx.bodyAsClass(EscalationRequest.class);
                center.requestResolution(Integer.parseInt(ctx.pathParam("id")), userId,
                        request == null ? null : request.note());
                ctx.status(202).json(Map.of("message", "An administrator has been notified"));
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/disputes/{id}/resolve", ctx -> {
            try {
                Integer adminId = ctx.sessionAttribute("userId");
                if (adminId == null) {
                    ctx.status(403).json(Map.of("error", "Authentication required"));
                    return;
                }
                ResolutionRequest request = ctx.bodyAsClass(ResolutionRequest.class);
                int disputeId = Integer.parseInt(ctx.pathParam("id"));
                disputes.resolve(disputeId, adminId,
                        request.type(), request.freelancerPercent(), request.notes());
                center.resolved(disputeId);
                ctx.status(204);
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/snapshot/export", ctx -> {
            try {
                byte[] bytes = snapshots.exportBytes();
                ctx.header("Content-Disposition",
                        "attachment; filename=\"activity-snapshot.ser\"");
                ctx.contentType("application/octet-stream");
                ctx.result(bytes);
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.post("/api/admin/snapshot/restore", ctx -> {
            try {
                InputStream input = new ByteArrayInputStream(ctx.bodyAsBytes());
                snapshots.restore(input);
                ctx.status(204);
            } catch (Exception ex) {
                ctx.status(400).json(Map.of("error",
                        "The snapshot is corrupted or incompatible. Choose another .ser file."));
            }
        });
    }
}
