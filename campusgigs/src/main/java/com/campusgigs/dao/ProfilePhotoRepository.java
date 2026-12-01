package com.campusgigs.dao;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

public interface ProfilePhotoRepository {
    record Photo(String contentType, byte[] data, LocalDateTime updatedAt) {}

    void save(int userId, String contentType, byte[] data);

    Optional<Photo> find(int userId);

    boolean delete(int userId);

    /** userId -> last update time in epoch millis, for every user with a photo (used for cache busting). */
    Map<Integer, Long> versions();
}
