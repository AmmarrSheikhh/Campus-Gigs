package com.campusgigs.dao;

import com.campusgigs.model.GigActivity;
import java.util.List;

public interface GigActivityRepository {
    List<GigActivity> findByUser(int userId);
}
