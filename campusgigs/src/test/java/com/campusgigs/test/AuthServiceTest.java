
package com.campusgigs.test;

import com.campusgigs.bl.AuthService;
import com.campusgigs.dal.hibernate.SkillDAO;
import com.campusgigs.dal.hibernate.UserDAO;
import com.campusgigs.model.Client;
import com.campusgigs.model.User;
import com.campusgigs.util.PasswordHasher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    private FakeUserDAO users;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = new FakeUserDAO();
        service = new AuthService(users, new SkillDAO());
    }

    @Test
    void registrationStoresUserAndRejectsDuplicateEmail() {

        Client client = new Client(
                "Test User",
                "test@example.com",
                PasswordHasher.hash("secret123"),
                "CS",
                "A"
        );

        assertTrue(service.register(client));

        assertSame(
                client,
                users.findByEmail("test@example.com")
        );

        Client duplicate = new Client(
                "Another User",
                "test@example.com",
                PasswordHasher.hash("secret123"),
                "CS",
                "B"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.register(duplicate)
        );
    }

    @Test
    void loginAcceptsCorrectPassword() {

        Client client = new Client(
                "Test User",
                "test@example.com",
                PasswordHasher.hash("secret123"),
                "CS",
                "A"
        );

        users.save(client);

        assertSame(
                client,
                service.login("test@example.com", "secret123")
        );
    }

    @Test
    void loginRejectsWrongPasswordAndSuspendedAccount() {

        Client client = new Client(
                "Test User",
                "test@example.com",
                PasswordHasher.hash("secret123"),
                "CS",
                "A"
        );

        users.save(client);

        assertNull(
                service.login("test@example.com", "wrong")
        );

        client.setActive(false);

        assertNull(
                service.login("test@example.com", "secret123")
        );
    }

    @Test
    void passwordHashIsNotStoredAsPlainText() {

        String raw = "CampusGigs@123";

        String hash = PasswordHasher.hash(raw);

        assertNotEquals(raw, hash);
        assertTrue(PasswordHasher.verify(raw, hash));
    }

    @Test
    void emptyPasswordCannotBeHashed() {

        assertThrows(
                IllegalArgumentException.class,
                () -> PasswordHasher.hash(" ")
        );
    }

    private static class FakeUserDAO extends UserDAO {

        private final Map<String, User> data = new HashMap<>();

        @Override
        public User findByEmail(String email) {
            return data.get(email.toLowerCase(Locale.ROOT));
        }

        @Override
        public void save(User user) {
            data.put(
                    user.getEmail().toLowerCase(Locale.ROOT),
                    user
            );
        }

        @Override
        public List<User> findAll() {
            return new ArrayList<>(data.values());
        }

        @Override
        public void updateStatus(int id, boolean active) {

            data.values()
                    .stream()
                    .filter(u -> u.getUserId() == id)
                    .findFirst()
                    .orElseThrow()
                    .setActive(active);
        }

        @Override
        public void updateProfile(User user) {
            data.put(
                    user.getEmail().toLowerCase(Locale.ROOT),
                    user
            );
        }
    }
}

