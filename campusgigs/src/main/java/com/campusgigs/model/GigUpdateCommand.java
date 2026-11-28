package com.campusgigs.model;

import java.time.LocalDateTime;
import java.util.List;

public record GigUpdateCommand(String title, String description, LocalDateTime deadline,
                               List<Integer> skillIds) {}
