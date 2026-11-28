package com.campusgigs.model;

public record EscrowStatus(String code) {
    public static final EscrowStatus HELD = new EscrowStatus("HELD");
    public static final EscrowStatus FROZEN = new EscrowStatus("FROZEN");
    public static final EscrowStatus RELEASED = new EscrowStatus("RELEASED");
    public static final EscrowStatus REFUNDED = new EscrowStatus("REFUNDED");
    public static final EscrowStatus SPLIT = new EscrowStatus("SPLIT");

    public EscrowStatus {
        if (code == null) throw new IllegalArgumentException("Escrow status is required");
    }
    public void assertCanFreeze() {
        if (!HELD.code.equals(code)) throw new IllegalStateException("Only HELD escrow can be frozen");
    }
    public void assertCanRelease() {
        if (FROZEN.code.equals(code)) throw new IllegalStateException("Frozen escrow cannot be released");
        if (!HELD.code.equals(code)) throw new IllegalStateException("Escrow is not held");
    }
}
