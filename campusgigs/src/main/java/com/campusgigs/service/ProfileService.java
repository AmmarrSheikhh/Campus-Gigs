package com.campusgigs.service;

import com.campusgigs.dao.SkillRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Freelancer;
import com.campusgigs.model.Skill;
import com.campusgigs.model.User;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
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
        if (hourlyRate == null || hourlyRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Hourly rate cannot be negative");
        }
        User found = users.findById(userId);
        if (!(found instanceof Freelancer freelancer)) {
            throw new IllegalArgumentException("This account is not a freelancer");
        }
        freelancer.setBio(bio);
        freelancer.setHourlyRate(hourlyRate.setScale(2, java.math.RoundingMode.HALF_UP));
        Set<Skill> selected = new HashSet<>();
        if (skillNames != null) {
            for (String name : skillNames) {
                if (name != null && !name.isBlank()) selected.add(skills.findOrCreate(name.trim()));
            }
        }
        freelancer.setSkills(selected);
        users.updateProfile(freelancer);
    }

    public void removeSkill(int userId, int skillId) {
        User found = users.findById(userId);
        if (!(found instanceof Freelancer freelancer)) {
            throw new IllegalArgumentException("This account is not a freelancer");
        }
        freelancer.getSkills().removeIf(skill -> skill.getSkillId() == skillId);
        users.updateProfile(freelancer);
    }
}
