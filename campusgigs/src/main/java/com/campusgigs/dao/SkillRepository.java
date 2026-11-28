package com.campusgigs.dao;

import com.campusgigs.model.Skill;
import java.util.List;

public interface SkillRepository {
    Skill findOrCreate(String name);
    List<Skill> findAll();
}
