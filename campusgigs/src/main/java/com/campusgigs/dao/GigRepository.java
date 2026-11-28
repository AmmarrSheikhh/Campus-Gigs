package com.campusgigs.dao;

import com.campusgigs.model.GigFilter;
import com.campusgigs.model.GigSummary;
import com.campusgigs.model.GigUpdateCommand;
import java.util.List;
import java.util.Optional;

public interface GigRepository {
    Optional<GigSummary> findById(int gigId);
    List<GigSummary> findOpen(GigFilter filter, int offset, int limit);
    long countOpen(GigFilter filter);
    List<GigSummary> findByUser(int userId);
    void updateOpen(int gigId, int clientId, GigUpdateCommand update);
    void hire(int gigId, int clientId, int applicationId);
    void submitWork(int gigId, int freelancerId, String notes);
}
