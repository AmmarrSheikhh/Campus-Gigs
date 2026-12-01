package com.campusgigs.service;

import com.campusgigs.dao.ResumeRepository;
import com.campusgigs.dao.ResumeRepository.Info;
import com.campusgigs.dao.ResumeRepository.Resume;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Freelancer;
import com.campusgigs.model.User;
import java.nio.charset.StandardCharsets;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * Freelancer resumes. Only PDF is accepted because browsers can show it inline on the profile;
 * the file's signature is checked, not just its name.
 */
public class ResumeService {
    public static final int MAX_BYTES = 4 * 1024 * 1024;

    private final UserRepository users;
    private final ResumeRepository resumes;

    public ResumeService(UserRepository users, ResumeRepository resumes) {
        this.users = Objects.requireNonNull(users);
        this.resumes = Objects.requireNonNull(resumes);
    }

    public void upload(int freelancerId, String fileName, byte[] data) {
        User user = users.findById(freelancerId);
        if (!(user instanceof Freelancer) || !user.isActive()) {
            throw new SecurityException("Active freelancer account required");
        }
        if (data == null || data.length == 0) throw new IllegalArgumentException("Choose a PDF file to upload");
        if (data.length > MAX_BYTES) throw new IllegalArgumentException("The resume must be 4 MB or smaller");
        if (!isPdf(data)) throw new IllegalArgumentException("Upload your resume as a PDF file");
        resumes.save(freelancerId, cleanName(fileName), data);
    }

    public void remove(int freelancerId) {
        resumes.delete(freelancerId);
    }

    /** Resume details for a freelancer's profile; empty when they haven't uploaded one. */
    public Optional<Info> info(int freelancerId) {
        requireFreelancer(freelancerId);
        return resumes.info(freelancerId);
    }

    public Resume file(int freelancerId) {
        requireFreelancer(freelancerId);
        return resumes.find(freelancerId).orElseThrow(() -> new NoSuchElementException("No resume uploaded"));
    }

    private void requireFreelancer(int freelancerId) {
        User user = users.findById(freelancerId);
        if (!(user instanceof Freelancer) || !user.isActive()) throw new NoSuchElementException("Freelancer not found");
    }

    static boolean isPdf(byte[] data) {
        return data.length >= 5 && new String(data, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-");
    }

    /** Keeps a safe, readable file name ending in .pdf. */
    static String cleanName(String fileName) {
        String name = fileName == null ? "" : fileName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9 ._()-]", "_").trim();
        if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) name = name.substring(0, name.length() - 4);
        if (name.isBlank()) name = "resume";
        if (name.length() > 100) name = name.substring(0, 100);
        return name + ".pdf";
    }
}
