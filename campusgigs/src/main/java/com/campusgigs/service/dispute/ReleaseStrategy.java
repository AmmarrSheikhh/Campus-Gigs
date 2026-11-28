package com.campusgigs.service.dispute;

import java.math.BigDecimal;

public class ReleaseStrategy implements ResolutionStrategy {
    @Override public String typeCode() { return "RELEASE"; }
    @Override public void validate(BigDecimal percent) {}
    @Override public PayoutAllocation allocate(BigDecimal amount, BigDecimal percent) {
        return new PayoutAllocation(amount.setScale(2), BigDecimal.ZERO.setScale(2),
                "COMPLETED", "RELEASED");
    }
}
