package com.campusgigs.service;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import java.util.List;

public class AdminService {
    private final UserRepository users;

    public AdminService(UserRepository users) {
        this.users = users;
    }

    public List<User> listUsers() {
        return users.findAll();
    }

    public void updateStatus(int id, String status) {
        if (!"ACTIVE".equals(status) && !"SUSPENDED".equals(status)) {
            throw new IllegalArgumentException("Status must be ACTIVE or SUSPENDED");
        }
        if (users.findById(id) == null) {
            throw new IllegalArgumentException("User not found");
        }
        users.updateStatus(id, status);
    }
}
