package com.campusgigs.service.dispute;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class SplitStrategy implements ResolutionStrategy {
    @Override public String typeCode() { return "SPLIT"; }
    @Override public void validate(BigDecimal percent) {
        if (percent == null || percent.compareTo(BigDecimal.ZERO) < 0
                || percent.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Freelancer percent must be between 0 and 100");
        }
    }
    @Override public PayoutAllocation allocate(BigDecimal amount, BigDecimal percent) {
        validate(percent);
        BigDecimal freelancer = amount.multiply(percent)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal client = amount.setScale(2).subtract(freelancer);
        return new PayoutAllocation(freelancer, client, "COMPLETED", "SPLIT");
    }
}
