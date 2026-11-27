
package com.campusgigs.bl;

import com.campusgigs.dal.hibernate.*;
import com.campusgigs.model.*;
import com.campusgigs.util.PasswordHasher;

import java.util.*;

public class AuthService {

    private final UserDAO userDAO;
    private final SkillDAO skillDAO;

    public AuthService() {
        this(new UserDAO(), new SkillDAO());
    }

    public AuthService(UserDAO userDAO, SkillDAO skillDAO) {
        this.userDAO = Objects.requireNonNull(userDAO);
        this.skillDAO = Objects.requireNonNull(skillDAO);
    }

    public boolean register(User user) {

        if (user == null) {
            throw new IllegalArgumentException("User is required");
        }

        if (user.getFullName() == null ||
                user.getFullName().isBlank()) {
            throw new IllegalArgumentException("Full name is required");
        }

        if (user.getEmail() == null ||
                !user.getEmail().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email");
        }

        if (user.getPasswordHash() == null ||
                user.getPasswordHash().isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }

        if (userDAO.findByEmail(user.getEmail()) != null) {
            throw new IllegalArgumentException(
                    "An account with this email already exists"
            );
        }

        userDAO.save(user);
        return true;
    }

    public User login(String email, String password) {

        if (email == null || password == null || password.isEmpty()) {
            return null;
        }

        User user = userDAO.findByEmail(email.trim());

        if (user == null ||
                !user.isActive() ||
                !PasswordHasher.verify(password, user.getPasswordHash())) {
            return null;
        }

        return user;
    }

    public void updateFreelancerProfile(
            int userId,
            String bio,
            double hourlyRate,
            Collection<String> skillNames
    ) {

        if (hourlyRate < 0) {
            throw new IllegalArgumentException(
                    "Hourly rate cannot be negative"
            );
        }

        User found = userDAO.findAll()
                .stream()
                .filter(u -> u.getUserId() == userId)
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found")
                );

        if (!(found instanceof Freelancer freelancer)) {
            throw new IllegalArgumentException(
                    "This account is not a freelancer"
            );
        }

        freelancer.setBio(bio);
        freelancer.setHourlyRate(hourlyRate);

        Set<Skill> skills = new HashSet<>();

        if (skillNames != null) {
            for (String name : skillNames) {
                if (name != null && !name.isBlank()) {
                    skills.add(skillDAO.findOrCreateSkill(name));
                }
            }
        }

        freelancer.setSkills(skills);
        userDAO.updateProfile(freelancer);
    }

    public void toggleUserSuspension(int id, boolean active) {
        userDAO.updateStatus(id, active);
    }

    public List<User> getAllUsers() {
        return userDAO.findAll();
    }
}
