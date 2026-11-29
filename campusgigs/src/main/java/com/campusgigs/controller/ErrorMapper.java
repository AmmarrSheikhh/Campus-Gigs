package com.campusgigs.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Map;
import java.util.NoSuchElementException;

public final class ErrorMapper {
    private static final Logger LOGGER = LoggerFactory.getLogger(ErrorMapper.class);

    public static void handle(Context ctx, Exception ex) {
        if (ex instanceof JsonProcessingException) {
            ctx.status(400).json(Map.of("error", "Invalid request body"));
            return;
        }
        int status = ex instanceof IllegalArgumentException || ex instanceof BadRequestResponse ? 400
                : ex instanceof IllegalStateException ? 409 : 500;
        if (ex instanceof SecurityException) status = 403;
        if (ex instanceof NoSuchElementException) status = 404;
        if (status >= 500) LOGGER.error("Unhandled API request failure", ex);
        String message = status >= 500 ? "Something went wrong on the server. Please try again."
                : ex.getMessage() == null ? "Request failed" : ex.getMessage();
        ctx.status(status).json(Map.of("error", message));
    }
}
