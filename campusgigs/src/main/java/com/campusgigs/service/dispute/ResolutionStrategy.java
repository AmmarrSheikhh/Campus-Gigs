package com.campusgigs.service.dispute;

import java.math.BigDecimal;

public interface ResolutionStrategy {
    String typeCode();
    PayoutAllocation allocate(BigDecimal escrowAmount, BigDecimal freelancerPercent);
    void validate(BigDecimal percent);
}
