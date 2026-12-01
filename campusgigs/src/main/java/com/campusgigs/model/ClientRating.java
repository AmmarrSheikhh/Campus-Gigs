package com.campusgigs.model;

import java.math.BigDecimal;

/** Average rating a client has received from freelancers. */
public record ClientRating(int clientId, BigDecimal rating, int reviewCount) {}
