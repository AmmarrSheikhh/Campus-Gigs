package com.campusgigs.controller;

import com.campusgigs.service.PortfolioService;
import com.campusgigs.service.PortfolioService.ProjectInput;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class PortfolioController {
    public record ProjectRequest(String title, String description, String projectUrl,
                                 List<String> tech, LocalDate completedOn) {}
    public record ReviewRequest(Integer rating, String comment) {}

    public PortfolioController(Javalin app, PortfolioService portfolio) {
        // Freelancer: manage own portfolio and preview own public profile
        app.get("/api/freelancer/projects", ctx -> handle(ctx,
                () -> ctx.json(portfolio.listProjects(userId(ctx)))));
        app.post("/api/freelancer/projects", ctx -> handle(ctx, () -> {
            int id = portfolio.addProject(userId(ctx), input(ctx));
            ctx.status(201).json(Map.of("projectId", id));
        }));
        app.put("/api/freelancer/projects/{projectId}", ctx -> handle(ctx, () -> {
            portfolio.updateProject(userId(ctx), pathId(ctx, "projectId"), input(ctx));
            ctx.status(204);
        }));
        app.delete("/api/freelancer/projects/{projectId}", ctx -> handle(ctx, () -> {
            portfolio.deleteProject(userId(ctx), pathId(ctx, "projectId"));
            ctx.status(204);
        }));
        app.get("/api/freelancer/showcase", ctx -> handle(ctx,
                () -> ctx.json(portfolio.showcase(userId(ctx)))));

        // Client: view a freelancer's profile, review finished gigs
        app.get("/api/client/freelancers/{freelancerId}", ctx -> handle(ctx,
                () -> ctx.json(portfolio.showcase(pathId(ctx, "freelancerId")))));
        app.post("/api/client/gigs/{gigId}/review", ctx -> handle(ctx, () -> {
            ReviewRequest req = ctx.bodyAsClass(ReviewRequest.class);
            if (req == null) throw new IllegalArgumentException("Rating is required");
            portfolio.review(userId(ctx), pathId(ctx, "gigId"), req.rating(), req.comment());
            ctx.status(201).json(Map.of("message", "Review saved"));
        }));
        app.get("/api/client/reviews", ctx -> handle(ctx,
                () -> ctx.json(portfolio.reviewedGigIds(userId(ctx)))));
    }

    private static ProjectInput input(Context ctx) {
        ProjectRequest req = ctx.bodyAsClass(ProjectRequest.class);
        if (req == null) throw new IllegalArgumentException("Project details are required");
        return new ProjectInput(req.title(), req.description(), req.projectUrl(), req.tech(),
                req.completedOn());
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

    private static int pathId(Context ctx, String name) {
        try {
            return Integer.parseInt(ctx.pathParam(name));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid " + name);
        }
    }
}
