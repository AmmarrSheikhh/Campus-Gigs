package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Browse filter for open gigs.
 *
 * @param search keyword matched against title and description (case-insensitive), optional
 * @param sort   one of {@code deadline} (default), {@code newest}, {@code budget_desc}, {@code budget_asc}
 */
public record GigFilter(Integer skillId, BigDecimal minBudget, BigDecimal maxBudget,
                        LocalDateTime deadlineBefore, String search, String sort) {
    public GigFilter(Integer skillId, BigDecimal minBudget, BigDecimal maxBudget,
                     LocalDateTime deadlineBefore) {
        this(skillId, minBudget, maxBudget, deadlineBefore, null, null);
    }
}
