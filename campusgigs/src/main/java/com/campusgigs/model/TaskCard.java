package com.campusgigs.model;

import java.time.LocalDateTime;

/** A card on a gig's To do / Doing / Done board. status is TODO, DOING or DONE. */
public record TaskCard(int cardId, int gigId, String title, String status, int createdBy,
                       String createdByName, LocalDateTime createdAt) {}
