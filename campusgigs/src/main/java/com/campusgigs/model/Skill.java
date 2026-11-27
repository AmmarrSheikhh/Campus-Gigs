
package com.campusgigs.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.*;

@Entity
@Table(name = "SKILLS")
public class Skill implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "skill_id")
    private int skillId;

    @Column(
            name = "skill_name",
            length = 60,
            unique = true,
            nullable = false
    )
    private String skillName;

    @ManyToMany(mappedBy = "skills")
    private Set<Freelancer> freelancers = new HashSet<>();

    protected Skill() {}

    public Skill(String name) {
        skillName = name;
    }

    public int getSkillId() {
        return skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String v) {
        skillName = v;
    }

    @Override
    public boolean equals(Object o) {
        return this == o ||
                (o instanceof Skill s &&
                        skillName != null &&
                        skillName.equalsIgnoreCase(s.skillName));
    }

    @Override
    public int hashCode() {
        return skillName == null
                ? 0
                : skillName.toLowerCase(Locale.ROOT).hashCode();
    }

    @Override
    public String toString() {
        return skillName;
    }
}
