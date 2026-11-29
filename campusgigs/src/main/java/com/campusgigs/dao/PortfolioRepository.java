package com.campusgigs.dao;

import com.campusgigs.model.CompletedGig;
import com.campusgigs.model.PortfolioProject;
import java.time.LocalDate;
import java.util.List;

public interface PortfolioRepository {
    List<PortfolioProject> findByFreelancer(int freelancerId);

    int create(int freelancerId, String title, String description, String projectUrl,
               List<String> tech, LocalDate completedOn);

    /** @return false when the project does not exist or belongs to another freelancer */
    boolean update(int projectId, int freelancerId, String title, String description,
                   String projectUrl, List<String> tech, LocalDate completedOn);

    /** @return false when the project does not exist or belongs to another freelancer */
    boolean delete(int projectId, int freelancerId);

    List<CompletedGig> findCompletedGigs(int freelancerId);
}
