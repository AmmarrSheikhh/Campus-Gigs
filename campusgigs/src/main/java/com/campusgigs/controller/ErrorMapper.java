package com.campusgigs.controller;

import io.javalin.http.Context;
import java.util.Map;

public final class ErrorMapper {
    public static void handle(Context ctx, Exception ex) {
        int status = ex instanceof IllegalArgumentException ? 400
                : ex instanceof IllegalStateException ? 409 : 500;
        ctx.status(status).json(Map.of("error", ex.getMessage() == null ? "Request failed" : ex.getMessage()));
    }
}
