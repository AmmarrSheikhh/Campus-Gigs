package com.campusgigs.controller;

import com.campusgigs.model.CreateGigCommand;
import com.campusgigs.model.GigFilter;
import com.campusgigs.model.GigUpdateCommand;
import com.campusgigs.service.GigService;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class GigController {
    public record CreateGigRequest(String title, String description, BigDecimal budget,
                                   LocalDateTime deadline, List<Integer> skillIds) {}
    public record ApplicationRequest(String coverNote, BigDecimal proposedBid) {}
    public record SubmissionRequest(String notes) {}

    public GigController(Javalin app, GigService gigs) {
        app.get("/api/gigs", ctx -> handle(ctx, () -> {
            GigFilter filter = new GigFilter(integerQuery(ctx, "skillId"),
                    decimalQuery(ctx, "minBudget"), decimalQuery(ctx, "maxBudget"),
                    dateQuery(ctx, "deadlineBefore"), ctx.queryParam("q"),
                    ctx.queryParam("sort"));
            int page = integerOrDefault(ctx, "page", 1);
            int pageSize = integerOrDefault(ctx, "pageSize", 20);
            ctx.json(gigs.browse(filter, page, pageSize));
        }));
        app.get("/api/gigs/{gigId}", ctx -> handle(ctx,
                () -> ctx.json(gigs.get(pathId(ctx, "gigId")))));
        app.get("/api/me/gigs", ctx -> handle(ctx,
                () -> ctx.json(gigs.mine(sessionUserId(ctx)))));

        app.post("/api/client/gigs", ctx -> handle(ctx, () -> {
            CreateGigRequest request = ctx.bodyAsClass(CreateGigRequest.class);
            if (request == null) throw new IllegalArgumentException("Gig details are required");
            int gigId = gigs.create(new CreateGigCommand(sessionUserId(ctx), request.title(),
                    request.description(), request.budget(), request.deadline(), request.skillIds()));
            ctx.status(201).json(new CreatedGig(gigId));
        }));
        app.put("/api/client/gigs/{gigId}", ctx -> handle(ctx, () -> {
            GigUpdateCommand request = ctx.bodyAsClass(GigUpdateCommand.class);
            gigs.update(pathId(ctx, "gigId"), sessionUserId(ctx), request);
            ctx.status(204);
        }));
        app.delete("/api/client/gigs/{gigId}", ctx -> handle(ctx, () -> {
            gigs.cancel(pathId(ctx, "gigId"), sessionUserId(ctx));
            ctx.status(204);
        }));
        app.get("/api/client/gigs/{gigId}/applications", ctx -> handle(ctx,
                () -> ctx.json(gigs.applicationsFor(pathId(ctx, "gigId"), sessionUserId(ctx)))));
        app.post("/api/client/gigs/{gigId}/applications/{applicationId}/hire", ctx ->
                handle(ctx, () -> {
                    gigs.hire(pathId(ctx, "gigId"), sessionUserId(ctx),
                            pathId(ctx, "applicationId"));
                    ctx.status(204);
                }));
        app.post("/api/client/gigs/{gigId}/hire-requests/{freelancerId}", ctx -> handle(ctx, () -> {
            int requestId = gigs.requestHire(pathId(ctx, "gigId"), sessionUserId(ctx),
                    pathId(ctx, "freelancerId"));
            ctx.status(201).json(java.util.Map.of("requestId", requestId));
        }));
        app.get("/api/freelancer/hire-requests", ctx -> handle(ctx,
                () -> ctx.json(gigs.pendingHireRequests(sessionUserId(ctx)))));
        app.post("/api/freelancer/hire-requests/{requestId}/accept", ctx -> handle(ctx, () -> {
            gigs.respondToHireRequest(pathId(ctx, "requestId"), sessionUserId(ctx), true);
            ctx.status(204);
        }));
        app.post("/api/freelancer/hire-requests/{requestId}/decline", ctx -> handle(ctx, () -> {
            gigs.respondToHireRequest(pathId(ctx, "requestId"), sessionUserId(ctx), false);
            ctx.status(204);
        }));
        app.post("/api/client/gigs/{gigId}/approve", ctx -> handle(ctx, () -> {
            gigs.approve(pathId(ctx, "gigId"), sessionUserId(ctx));
            ctx.status(204);
        }));

        app.post("/api/freelancer/gigs/{gigId}/applications", ctx -> handle(ctx, () -> {
            ApplicationRequest request = ctx.bodyAsClass(ApplicationRequest.class);
            if (request == null) throw new IllegalArgumentException("Application details are required");
            gigs.apply(pathId(ctx, "gigId"), sessionUserId(ctx),
                    request.coverNote(), request.proposedBid());
            ctx.status(201).json(new AcceptedApplication("Application submitted"));
        }));
        app.post("/api/freelancer/gigs/{gigId}/submit", ctx -> handle(ctx, () -> {
            SubmissionRequest request = ctx.bodyAsClass(SubmissionRequest.class);
            if (request == null) throw new IllegalArgumentException("Submission notes are required");
            gigs.submit(pathId(ctx, "gigId"), sessionUserId(ctx), request.notes());
            ctx.status(204);
        }));
    }

    private record CreatedGig(int gigId) {}
    private record AcceptedApplication(String message) {}

    private static void handle(Context ctx, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            ErrorMapper.handle(ctx, ex);
        }
    }

    private static int sessionUserId(Context ctx) {
        Integer userId = ctx.sessionAttribute("userId");
        if (userId == null) throw new IllegalArgumentException("Authentication required");
        return userId;
    }

    private static int pathId(Context ctx, String name) {
        return Integer.parseInt(ctx.pathParam(name));
    }

    private static int integerOrDefault(Context ctx, String name, int defaultValue) {
        String value = ctx.queryParam(name);
        return value == null ? defaultValue : Integer.parseInt(value);
    }

    private static Integer integerQuery(Context ctx, String name) {
        String value = ctx.queryParam(name);
        return value == null ? null : Integer.valueOf(value);
    }

    private static BigDecimal decimalQuery(Context ctx, String name) {
        String value = ctx.queryParam(name);
        return value == null ? null : new BigDecimal(value);
    }

    private static LocalDateTime dateQuery(Context ctx, String name) {
        String value = ctx.queryParam(name);
        return value == null ? null : LocalDateTime.parse(value);
    }
}
