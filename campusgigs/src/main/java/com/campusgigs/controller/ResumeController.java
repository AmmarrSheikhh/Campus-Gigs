package com.campusgigs.controller;

import com.campusgigs.service.ResumeService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Freelancer resume upload (PDF, raw request body) and viewing for any signed-in user. */
public final class ResumeController {
    public ResumeController(Javalin app, ResumeService resumes) {
        app.put("/api/freelancer/resume", ctx -> handle(ctx, () -> {
            resumes.upload(userId(ctx), ctx.queryParam("name"), ctx.bodyAsBytes());
            ctx.status(204);
        }));
        app.delete("/api/freelancer/resume", ctx -> handle(ctx, () -> {
            resumes.remove(userId(ctx));
            ctx.status(204);
        }));
        // "/api/freelancers/..." (plural) is open to every signed-in role, unlike "/api/freelancer/..."
        app.get("/api/freelancers/{id}/resume/info", ctx -> handle(ctx, () -> {
            Map<String, Object> body = new LinkedHashMap<>();
            resumes.info(id(ctx)).ifPresentOrElse(info -> {
                body.put("hasResume", true);
                body.put("fileName", info.fileName());
                body.put("size", info.size());
                body.put("uploadedAt", info.uploadedAt());
            }, () -> body.put("hasResume", false));
            ctx.json(body);
        }));
        app.get("/api/freelancers/{id}/resume", ctx -> handle(ctx, () -> {
            var resume = resumes.file(id(ctx));
            String ascii = resume.fileName().replace("\"", "");
            String encoded = URLEncoder.encode(resume.fileName(), StandardCharsets.UTF_8).replace("+", "%20");
            boolean download = "1".equals(ctx.queryParam("download"));
            ctx.header("Content-Disposition", (download ? "attachment" : "inline")
                    + "; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded);
            ctx.header("X-Content-Type-Options", "nosniff");
            ctx.header("Cache-Control", "private, no-cache");
            ctx.contentType("application/pdf");
            ctx.result(resume.data());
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

    private static int id(Context ctx) {
        try {
            return Integer.parseInt(ctx.pathParam("id"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid freelancer");
        }
    }
}
