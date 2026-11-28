
package com.campusgigs.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.*;

@Entity
@Table(name = "FREELANCER_PROFILES")
@DiscriminatorValue("FREELANCER")
@PrimaryKeyJoinColumn(name = "freelancer_id")
public class Freelancer extends User {

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String bio;

    @Column(name = "hourly_rate", precision = 8, scale = 2)
    private BigDecimal hourlyRate = BigDecimal.ZERO.setScale(2);

    @Column(name = "avg_rating", precision = 3, scale = 2)
    private BigDecimal rating = BigDecimal.ZERO.setScale(2);

    @ManyToMany(
            fetch = FetchType.EAGER,
            cascade = {CascadeType.PERSIST, CascadeType.MERGE}
    )
    @JoinTable(
            name = "FREELANCER_SKILLS",
            joinColumns = @JoinColumn(name = "freelancer_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id")
    )
    private Set<Skill> skills = new HashSet<>();

    protected Freelancer() {}

    public Freelancer(String name, String email, String hash) {
        super(name, email, hash);
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String v) {
        bio = v;
    }

    public void setHourlyRate(BigDecimal v) {
        hourlyRate = v;
    }
    public void setHourlyRate(double v) {
        hourlyRate = BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public BigDecimal getHourlyRate() { return hourlyRate; }

    public BigDecimal getRating() {
        return rating;
    }

    public void setRating(double v) {
        rating = BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public Set<Skill> getSkills() {
        return skills;
    }

    public void setSkills(Set<Skill> v) {
        skills = v == null ? new HashSet<>() : v;
    }

    public void addSkill(Skill s) {
        skills.add(s);
    }

    @Override public String roleCode() { return "FREELANCER"; }
    @Override public String dashboardRoute() { return "/freelancer"; }
}
