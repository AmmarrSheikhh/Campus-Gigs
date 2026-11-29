package com.campusgigs.test;

import com.campusgigs.dao.PasswordResetTokenRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import com.campusgigs.service.AuthService;
import com.campusgigs.util.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    private final PasswordHasher passwords = new PasswordHasher();

    private static PasswordResetTokenRepository noOpTokens() {
        return (PasswordResetTokenRepository) java.lang.reflect.Proxy.newProxyInstance(
                PasswordResetTokenRepository.class.getClassLoader(),
                new Class<?>[] { PasswordResetTokenRepository.class },
                (proxy, method, args) -> null);
    }

    @Test
    void hashesPasswordsWithRandomSaltAndVerifies() {
        String first = passwords.hash("CampusGigs@123");
        String second = passwords.hash("CampusGigs@123");

        assertNotEquals("CampusGigs@123", first);
        assertNotEquals(first, second);
        assertTrue(passwords.verify("CampusGigs@123", first));
        assertFalse(passwords.verify("wrong", first));
    }

    @Test
    void rejectsDuplicateEmailAndSuspendedLogin() {
        FakeUserRepository users = new FakeUserRepository();
        AuthService auth = new AuthService(users, passwords, noOpTokens());

        User client = auth.register("CLIENT", "Test User", "test@example.com",
                "secret123", Map.of("department", "CS", "campusBlock", "A"));
        assertTrue(users.findAll().contains(client));
        assertThrows(IllegalArgumentException.class,
                () -> auth.register("CLIENT", "Other", "TEST@example.com",
                        "secret123", Map.of()));

        assertSame(client, auth.login("test@example.com", "secret123"));
        client.setAccountStatus("SUSPENDED");
        assertNull(auth.login("test@example.com", "secret123"));
    }

    @Test
    void rejectsAdminSelfRegistration() {
        AuthService auth = new AuthService(new FakeUserRepository(), passwords, noOpTokens());
        assertThrows(IllegalArgumentException.class,
                () -> auth.register("ADMINISTRATOR", "Admin", "admin@example.com",
                        "secret123", Map.of()));
    }

    @Test
    void rejectsInvalidNameEmailPasswordAndMissingCredentials() {
        AuthService auth = new AuthService(new FakeUserRepository(), passwords, noOpTokens());
        assertThrows(IllegalArgumentException.class,
                () -> auth.register("CLIENT", " ", "client@example.com", "secret", Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> auth.register("CLIENT", "Client", "invalid-email", "secret", Map.of()));
        assertNull(auth.login(null, "secret"));
        assertNull(auth.login("missing@example.com", null));
        User existing = auth.register("FREELANCER", "Freelancer", "free@example.com",
                "secret", Map.of());
        assertNotNull(auth.login("free@example.com", "secret"));
        existing.setAccountStatus("SUSPENDED");
        assertNull(auth.login("free@example.com", "secret"));
        assertNull(auth.login("free@example.com", "wrong"));
    }

    private static class FakeUserRepository implements UserRepository {
        private final List<User> users = new ArrayList<>();

        @Override public void save(User user) { users.add(user); }
        @Override public User findByEmail(String email) {
            if (email == null) return null;
            return users.stream().filter(u ->
                    u.getEmail().equalsIgnoreCase(email.trim())).findFirst().orElse(null);
        }
        @Override public User findById(int id) {
            return users.stream().filter(u -> u.getUserId() == id).findFirst().orElse(null);
        }
        @Override public List<User> findAll() { return new ArrayList<>(users); }
        @Override public void updateProfile(User user) {}
        @Override public void updateStatus(int id, String status) {
            findById(id).setAccountStatus(status);
        }
    }
}