package com.campusgigs.controller;

import com.campusgigs.service.ProfilePhotoService;
import io.javalin.Javalin;
import io.javalin.http.Context;

/** Profile pictures for every role. Photos are only served to signed-in users. */
public final class ProfilePhotoController {
    public record PhotoRequest(String image) {}

    public ProfilePhotoController(Javalin app, ProfilePhotoService photos) {
        app.put("/api/me/photo", ctx -> handle(ctx, () -> {
            PhotoRequest req = ctx.bodyAsClass(PhotoRequest.class);
            photos.upload(userId(ctx), req == null ? null : req.image());
            ctx.status(204);
        }));
        app.delete("/api/me/photo", ctx -> handle(ctx, () -> {
            photos.remove(userId(ctx));
            ctx.status(204);
        }));
        app.get("/api/users/photos", ctx -> handle(ctx, () -> ctx.json(photos.versions())));
        app.get("/api/users/{userId}/photo", ctx -> handle(ctx, () -> {
            int id;
            try {
                id = Integer.parseInt(ctx.pathParam("userId"));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid user");
            }
            var photo = photos.photo(id);
            // The URL carries ?v=<updated time>, so a changed photo gets a new URL.
            ctx.header("Cache-Control", "private, max-age=86400");
            ctx.header("X-Content-Type-Options", "nosniff");
            ctx.contentType(photo.contentType());
            ctx.result(photo.data());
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
}
