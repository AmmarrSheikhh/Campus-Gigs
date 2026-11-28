package com.campusgigs.dao;

import com.campusgigs.model.ApplicationSummary;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ApplicationRepository {
    Optional<ApplicationSummary> findById(int applicationId);
    Optional<ApplicationSummary> findByGigAndFreelancer(int gigId, int freelancerId);
    List<ApplicationSummary> findByGig(int gigId);
    void save(int gigId, int freelancerId, String coverNote, BigDecimal proposedBid);
}
