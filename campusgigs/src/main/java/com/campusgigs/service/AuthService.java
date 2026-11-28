package com.campusgigs.service;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import com.campusgigs.model.UserFactory;
import com.campusgigs.util.PasswordEncoder;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;

public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final UserFactory userFactory;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = Objects.requireNonNull(users);
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder);
        this.userFactory = new UserFactory(passwordEncoder);
    }

    public User register(String role, String name, String email, String password,
                         Map<String, String> profile) {
        validateName(name);
        validateEmail(email);
        if (users.findByEmail(email.trim()) != null) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        User user = userFactory.create(role, name.trim(), email.trim().toLowerCase(Locale.ROOT),
                password, profile);
        users.save(user);
        return user;
    }

    public User login(String email, String password) {
        if (email == null || password == null) return null;
        User user = users.findByEmail(email.trim());
        if (user == null || !user.isActive()
                || !passwordEncoder.verify(password, user.getPasswordHash())) return null;
        return user;
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Full name is required");
    }

    private void validateEmail(String email) {
        if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email");
        }
    }
}
