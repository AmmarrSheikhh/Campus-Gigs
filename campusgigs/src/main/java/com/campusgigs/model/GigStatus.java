package com.campusgigs.model;

public enum GigStatus {
    OPEN,
    IN_PROGRESS,
    SUBMITTED,
    DISPUTED,
    COMPLETED,
    CANCELLED;

    public boolean canTransitionTo(GigStatus next) {
        if (next == null) return false;
        return switch (this) {
            case OPEN -> next == IN_PROGRESS || next == CANCELLED;
            case IN_PROGRESS -> next == SUBMITTED || next == DISPUTED;
            case SUBMITTED -> next == COMPLETED || next == DISPUTED;
            case DISPUTED -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
