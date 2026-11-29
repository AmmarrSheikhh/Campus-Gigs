package com.campusgigs.dao;

import com.campusgigs.model.TaskCard;
import java.util.List;
import java.util.Optional;

public interface TaskCardRepository {
    List<TaskCard> findByGig(int gigId);

    Optional<TaskCard> findById(int cardId);

    int create(int gigId, String title, int createdBy);

    boolean move(int cardId, int gigId, String status);

    /** Deletes only when createdBy matches. @return false otherwise */
    boolean delete(int cardId, int gigId, int createdBy);
}
