package com.campusgigs.test;

import com.campusgigs.dao.SkillRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Client;
import com.campusgigs.model.Freelancer;
import com.campusgigs.model.Skill;
import com.campusgigs.model.User;
import com.campusgigs.service.AdminService;
import com.campusgigs.service.ProfileService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ServiceCoverageTest {
    @Test
    void profileServiceValidatesAndUpdatesFreelancer() throws ReflectiveOperationException {
        FakeUsers users = new FakeUsers();
        Freelancer freelancer = new Freelancer("Freelancer", "free@campusgigs.local", "hash");
        users.byId.put(2, freelancer);
        ProfileService profiles = new ProfileService(users, new FakeSkills());

        profiles.updateProfile(2, "Student developer", new BigDecimal("25.50"),
                List.of("Java", "", " ", "SQL"));
        assertEquals("Student developer", freelancer.getBio());
        assertEquals(new BigDecimal("25.50"), freelancer.getHourlyRate());
        assertEquals(2, profiles.getSkills(2).size());

        assertThrows(IllegalArgumentException.class,
                () -> profiles.updateProfile(2, "bio", new BigDecimal("-1"), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> profiles.updateProfile(2, "bio", null, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> profiles.updateProfile(2, "bio", new BigDecimal("1000000"), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> profiles.removeSkill(99, 1));

        Skill java = new Skill("Java");
        java.lang.reflect.Field skillId = Skill.class.getDeclaredField("skillId");
        skillId.setAccessible(true);
        skillId.setInt(java, 10);
        freelancer.getSkills().clear();
        freelancer.getSkills().add(java);
        profiles.removeSkill(2, 10);
        assertTrue(freelancer.getSkills().isEmpty());
        profiles.updateProfile(2, "No skills", new BigDecimal("20"), null);
        assertTrue(freelancer.getSkills().isEmpty());
        profiles.replaceSkills(2, List.of("TypeScript", "TypeScript"));
        assertEquals(1, profiles.getSkills(2).size());
        assertThrows(IllegalArgumentException.class,
                () -> profiles.replaceSkills(2, List.of("x".repeat(61))));
        assertThrows(IllegalArgumentException.class,
                () -> profiles.removeSkill(2, 10));
    }

    @Test
    void profileServiceRejectsNonFreelancersAndAdminServiceValidatesStatus() {
        FakeUsers users = new FakeUsers();
        users.byId.put(1, new Client("Client", "client@campusgigs.local", "hash", "CS", "A"));
        ProfileService profiles = new ProfileService(users, new FakeSkills());
        assertThrows(IllegalArgumentException.class,
                () -> profiles.updateProfile(1, "bio", BigDecimal.ZERO, List.of()));

        users.byId.put(2, new Freelancer("Freelancer", "free@campusgigs.local", "hash"));
        AdminService admin = new AdminService(users);
        assertEquals(2, admin.listUsers().size());
        admin.updateStatus(2, "SUSPENDED");
        assertEquals("SUSPENDED", users.byId.get(2).getAccountStatus());
        assertThrows(IllegalArgumentException.class,
                () -> admin.updateStatus(2, "BLOCKED"));
        assertThrows(IllegalArgumentException.class,
                () -> admin.updateStatus(999, "ACTIVE"));
    }

    private static class FakeUsers implements UserRepository {
        private final Map<Integer, User> byId = new java.util.HashMap<>();

        @Override public void save(User user) { byId.put(user.getUserId(), user); }
        @Override public User findByEmail(String email) { return null; }
        @Override public User findById(int id) { return byId.get(id); }
        @Override public List<User> findAll() { return List.copyOf(byId.values()); }
        @Override public void updateProfile(User user) {}
        @Override public void updateStatus(int id, String status) {
            if (byId.get(id) != null) byId.get(id).setAccountStatus(status);
        }
    }

    private static class FakeSkills implements SkillRepository {
        @Override public Skill findOrCreate(String name) { return new Skill(name); }
        @Override public List<Skill> findAll() { return List.of(); }
    }
}
