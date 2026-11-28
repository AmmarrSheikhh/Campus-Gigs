package com.campusgigs;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.User;
import com.campusgigs.model.Client;
import com.campusgigs.model.Freelancer;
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

    public void seedClient(String name, String email, String password,
                           String department, String campusBlock) {
        if (users.findByEmail(email) == null) {
            users.save(new Client(name, email, passwordEncoder.hash(password),
                    department, campusBlock));
        }
    }

    public void seedFreelancer(String name, String email, String password) {
        if (users.findByEmail(email) == null) {
            users.save(new Freelancer(name, email, passwordEncoder.hash(password)));
        }
    }
}
