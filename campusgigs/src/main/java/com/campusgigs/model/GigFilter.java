package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record GigFilter(Integer skillId, BigDecimal minBudget, BigDecimal maxBudget,
                        LocalDateTime deadlineBefore) {}
