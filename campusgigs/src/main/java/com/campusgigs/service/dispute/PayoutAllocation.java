package com.campusgigs.service.dispute;

import java.math.BigDecimal;

public record PayoutAllocation(BigDecimal freelancerAmount, BigDecimal clientAmount,
                               String targetGigState, String targetEscrowState) {}
