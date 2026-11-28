package com.campusgigs.service.dispute;

import java.math.BigDecimal;

public class RefundStrategy implements ResolutionStrategy {
    @Override public String typeCode() { return "REFUND"; }
    @Override public void validate(BigDecimal percent) {}
    @Override public PayoutAllocation allocate(BigDecimal amount, BigDecimal percent) {
        return new PayoutAllocation(BigDecimal.ZERO.setScale(2), amount.setScale(2),
                "CANCELLED", "REFUNDED");
    }
}
