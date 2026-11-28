package com.campusgigs;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.User;
import com.campusgigs.util.PasswordEncoder;

public final class DataSeeder {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public void seedAdmin(String name, String email, String password, String adminCode) {
        if (users.findByEmail(email) == null) {
            users.save(new Administrator(name, email,
                    passwordEncoder.hash(password), adminCode));
        }
    }
}
