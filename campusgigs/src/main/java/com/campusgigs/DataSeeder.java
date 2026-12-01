package com.campusgigs;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.User;
import com.campusgigs.util.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DataSeeder {
    private static final Logger LOGGER = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Ensures the configured administrator exists and can sign in with the configured password.
     * The environment values are the source of truth: if the account already exists with a
     * different password (e.g. CAMPUS_GIGS_ADMIN_PASSWORD was changed after the first start),
     * the password is updated. Surrounding spaces, easy to paste into hosting dashboards, are ignored.
     */
    public void seedAdmin(String name, String email, String password, String adminCode) {
        String cleanEmail = email == null ? "" : email.trim();
        String cleanPassword = password == null ? "" : password.strip();
        if (cleanEmail.isEmpty() || cleanPassword.isEmpty()) {
            LOGGER.warn("Admin email or password is empty; no administrator was created or updated.");
            return;
        }
        if (password != null && !password.equals(cleanPassword)) {
            LOGGER.warn("CAMPUS_GIGS_ADMIN_PASSWORD had spaces at the start or end; they were ignored.");
        }
        User existing = users.findByEmail(cleanEmail);
        if (existing == null) {
            users.save(new Administrator(name, cleanEmail, passwordEncoder.hash(cleanPassword), adminCode));
            LOGGER.info("Created administrator {}", cleanEmail);
            return;
        }
        if (!(existing instanceof Administrator)) {
            LOGGER.warn("{} is registered as a {} account, so it can't be used as the administrator. "
                    + "Set CAMPUS_GIGS_ADMIN_EMAIL to a different email.", cleanEmail, existing.roleCode());
            return;
        }
        if (!passwordEncoder.verify(cleanPassword, existing.getPasswordHash())) {
            existing.setPasswordHash(passwordEncoder.hash(cleanPassword));
            users.updateProfile(existing);
            LOGGER.info("Administrator {} password updated from CAMPUS_GIGS_ADMIN_PASSWORD", cleanEmail);
        }
        if (!existing.isActive()) {
            LOGGER.warn("Administrator {} is {}; another admin must reactivate it.", cleanEmail,
                    existing.getAccountStatus());
        }
    }
}
