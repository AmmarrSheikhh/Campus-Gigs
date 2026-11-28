package com.campusgigs.dao;

import com.campusgigs.model.User;
import java.util.List;

public interface UserRepository {
    void save(User user);
    User findByEmail(String email);
    User findById(int id);
    List<User> findAll();
    void updateProfile(User user);
    void updateStatus(int id, String status);
}
