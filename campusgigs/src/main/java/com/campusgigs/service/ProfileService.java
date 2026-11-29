package com.campusgigs.service;

import com.campusgigs.dao.SkillRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Freelancer;
import com.campusgigs.model.Skill;
import com.campusgigs.model.User;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProfileService {
    private final UserRepository users;
    private final SkillRepository skills;

    public ProfileService(UserRepository users, SkillRepository skills) {
        this.users = users;
        this.skills = skills;
    }

    public void updateProfile(int userId, String bio, BigDecimal hourlyRate,
                              Collection<String> skillNames) {
        if (hourlyRate == null || hourlyRate.compareTo(BigDecimal.ZERO) < 0
                || hourlyRate.compareTo(new BigDecimal("999999.99")) > 0) {
            throw new IllegalArgumentException("Hourly rate must be between 0 and 999999.99");
        }
        Freelancer freelancer = requireFreelancer(userId);
        freelancer.setBio(bio);
        freelancer.setHourlyRate(hourlyRate.setScale(2, java.math.RoundingMode.HALF_UP));
        freelancer.setSkills(resolveSkills(skillNames));
        users.updateProfile(freelancer);
    }

    public Freelancer getProfile(int userId) {
        return requireFreelancer(userId);
    }

    public List<Skill> getSkills(int userId) {
        return requireFreelancer(userId).getSkills().stream()
                .sorted((left, right) -> String.CASE_INSENSITIVE_ORDER.compare(
                        left.getSkillName(), right.getSkillName()))
                .toList();
    }

    public void replaceSkills(int userId, Collection<String> skillNames) {
        Freelancer freelancer = requireFreelancer(userId);
        freelancer.setSkills(resolveSkills(skillNames));
        users.updateProfile(freelancer);
    }

    public void removeSkill(int userId, int skillId) {
        if (skillId <= 0) {
            throw new IllegalArgumentException("Skill id must be positive");
        }
        Freelancer freelancer = requireFreelancer(userId);
        boolean removed = freelancer.getSkills().removeIf(skill -> skill.getSkillId() == skillId);
        if (!removed) {
            throw new IllegalArgumentException("Skill is not assigned to this freelancer");
        }
        users.updateProfile(freelancer);
    }

    public List<Skill> allSkills() {
        return skills.findAll().stream()
                .sorted((left, right) -> String.CASE_INSENSITIVE_ORDER.compare(
                        left.getSkillName(), right.getSkillName()))
                .toList();
    }

    /**
     * Active freelancers for the client talent list.
     *
     * @param search    matched against name, bio and skill names (case-insensitive), optional
     * @param skillId   only freelancers with this skill, optional
     * @param maxRate   hourly rate ceiling, optional
     * @param minRating minimum average rating, optional
     * @param sort      {@code rating} (default), {@code rate_asc}, {@code rate_desc}, {@code newest}
     */
    public List<Freelancer> findFreelancers(String search, Integer skillId, BigDecimal maxRate,
                                            BigDecimal minRating, String sort) {
        String needle = search == null || search.isBlank() ? null
                : search.trim().toLowerCase(java.util.Locale.ROOT);
        java.util.Comparator<Freelancer> order = switch (sort == null ? "rating" : sort) {
            case "rate_asc" -> java.util.Comparator.comparing(Freelancer::getHourlyRate,
                    java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()));
            case "rate_desc" -> java.util.Comparator.comparing(Freelancer::getHourlyRate,
                    java.util.Comparator.nullsLast(java.util.Comparator.<BigDecimal>reverseOrder()));
            case "newest" -> java.util.Comparator.comparing(Freelancer::getCreatedAt,
                    java.util.Comparator.nullsLast(java.util.Comparator.<java.time.LocalDateTime>reverseOrder()));
            case "rating" -> java.util.Comparator.comparing(Freelancer::getRating,
                    java.util.Comparator.nullsLast(java.util.Comparator.<BigDecimal>reverseOrder()));
            default -> throw new IllegalArgumentException("Unknown sort option");
        };
        return users.findAll().stream()
                .filter(user -> user instanceof Freelancer && user.isActive())
                .map(Freelancer.class::cast)
                .filter(f -> skillId == null
                        || f.getSkills().stream().anyMatch(s -> s.getSkillId() == skillId))
                .filter(f -> maxRate == null
                        || (f.getHourlyRate() != null && f.getHourlyRate().compareTo(maxRate) <= 0))
                .filter(f -> minRating == null
                        || (f.getRating() != null && f.getRating().compareTo(minRating) >= 0))
                .filter(f -> needle == null || matches(f, needle))
                .sorted(order.thenComparing(Freelancer::getUserId))
                .toList();
    }

    private static boolean matches(Freelancer f, String needle) {
        if (contains(f.getFullName(), needle) || contains(f.getBio(), needle)) return true;
        return f.getSkills().stream().anyMatch(s -> contains(s.getSkillName(), needle));
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(java.util.Locale.ROOT).contains(needle);
    }

    private Freelancer requireFreelancer(int userId) {
        User found = users.findById(userId);
        if (!(found instanceof Freelancer freelancer)) {
            throw new IllegalArgumentException("Freelancer account not found");
        }
        return freelancer;
    }

    private Set<Skill> resolveSkills(Collection<String> skillNames) {
        Set<Skill> selected = new HashSet<>();
        if (skillNames == null) return selected;
        List<String> normalizedNames = new ArrayList<>();
        for (String name : skillNames) {
            if (name == null || name.isBlank()) continue;
            String cleanName = name.trim();
            if (cleanName.length() > 60) {
                throw new IllegalArgumentException("Skill names cannot exceed 60 characters");
            }
            normalizedNames.add(cleanName);
        }
        for (String name : normalizedNames) selected.add(skills.findOrCreate(name));
        return selected;
    }
}
