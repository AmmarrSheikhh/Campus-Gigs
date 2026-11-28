package com.campusgigs.test;

import com.campusgigs.model.GigStatus;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GigStatusTest {
    @Test
    void everyStatusAllowsOnlyTheDocumentedTransitions() {
        Map<GigStatus, Set<GigStatus>> allowed = Map.of(
                GigStatus.OPEN, EnumSet.of(GigStatus.IN_PROGRESS, GigStatus.CANCELLED),
                GigStatus.IN_PROGRESS, EnumSet.of(GigStatus.SUBMITTED, GigStatus.DISPUTED),
                GigStatus.SUBMITTED, EnumSet.of(GigStatus.COMPLETED, GigStatus.DISPUTED),
                GigStatus.DISPUTED, EnumSet.of(GigStatus.COMPLETED, GigStatus.CANCELLED),
                GigStatus.COMPLETED, EnumSet.noneOf(GigStatus.class),
                GigStatus.CANCELLED, EnumSet.noneOf(GigStatus.class));

        for (GigStatus current : GigStatus.values()) {
            for (GigStatus next : GigStatus.values()) {
                assertEquals(allowed.get(current).contains(next), current.canTransitionTo(next),
                        current + " -> " + next);
            }
            assertEquals(false, current.canTransitionTo(null));
        }
    }
}
