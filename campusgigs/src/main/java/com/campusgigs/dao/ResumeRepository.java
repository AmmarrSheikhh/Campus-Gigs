package com.campusgigs.dao;

import java.time.LocalDateTime;
import java.util.Optional;

/** One PDF resume per freelancer. */
public interface ResumeRepository {
    record Info(String fileName, int size, LocalDateTime uploadedAt) {}
    record Resume(String fileName, byte[] data, LocalDateTime uploadedAt) {}

    void save(int freelancerId, String fileName, byte[] data);

    Optional<Info> info(int freelancerId);

    Optional<Resume> find(int freelancerId);

    boolean delete(int freelancerId);
}
