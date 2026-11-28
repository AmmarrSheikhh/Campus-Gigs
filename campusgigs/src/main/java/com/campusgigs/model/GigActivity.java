package com.campusgigs.model;

import java.time.LocalDateTime;

public record GigActivity(int gigId, String title, String status, LocalDateTime createdAt) {}
