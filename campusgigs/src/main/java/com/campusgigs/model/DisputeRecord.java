package com.campusgigs.model;

import java.io.Serializable;

public record DisputeRecord(int disputeId, int gigId, int raisedByUserId,
                            String reason, String status) implements Serializable {}
