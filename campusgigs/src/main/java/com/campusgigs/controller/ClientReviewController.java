package com.campusgigs.controller;

import com.campusgigs.service.ClientReviewService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.Map;

/** Freelancers rate clients; anyone signed in can see a client's reputation. */
public final class ClientReviewController {
    public record ReviewRequest(Integer rating, String comment) {}

    public ClientReviewController(Javalin app, ClientReviewService reviews) {
        app.post("/api/freelancer/gigs/{gigId}/client-review", ctx -> handle(ctx, () -> {
            ReviewRequest req = ctx.bodyAsClass(ReviewRequest.class);
            if (req == null) throw new IllegalArgumentException("Rating is required");
            reviews.review(userId(ctx), pathId(ctx, "gigId"), req.rating(), req.comment());
            ctx.status(201).json(Map.of("message", "Client review saved"));
        }));
        app.get("/api/freelancer/client-reviews", ctx -> handle(ctx,
                () -> ctx.json(reviews.reviewedGigIds(userId(ctx)))));
        // "/api/clients/..." (plural) is open to every signed-in role, unlike "/api/client/..."
        app.get("/api/clients/ratings", ctx -> handle(ctx, () -> ctx.json(reviews.ratings())));
        app.get("/api/clients/{clientId}/profile", ctx -> handle(ctx,
                () -> ctx.json(reviews.profile(pathId(ctx, "clientId")))));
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
