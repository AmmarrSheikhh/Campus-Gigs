package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CreateGigCommand(int clientId, String title, String description,
                               BigDecimal budget, LocalDateTime deadline,
                               List<Integer> skillIds) {}
