package com.campusgigs.model;

import com.campusgigs.util.PasswordEncoder;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class UserFactory {
    @FunctionalInterface
    public interface UserCreator {
        User create(String name, String email, String encodedPassword, Map<String, String> profile);
    }

    private final Map<String, UserCreator> creators = new LinkedHashMap<>();
    private final PasswordEncoder passwordEncoder;

    public UserFactory(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        creators.put("CLIENT", (name, email, hash, profile) -> new Client(
                name, email, hash,
                profile.getOrDefault("department", ""),
                profile.getOrDefault("campusBlock", "")));
        creators.put("FREELANCER", (name, email, hash, profile) ->
                new Freelancer(name, email, hash));
    }

    public User create(String roleCode, String name, String email, String password,
                       Map<String, String> profile) {
        if (roleCode == null) throw new IllegalArgumentException("Role is required");
        UserCreator creator = creators.get(roleCode.toUpperCase(Locale.ROOT));
        if (creator == null) {
            throw new IllegalArgumentException("Self-registration is limited to CLIENT or FREELANCER");
        }
        return creator.create(name, email, passwordEncoder.hash(password),
                profile == null ? Map.of() : profile);
    }

    public Administrator createAdministrator(String name, String email, String password,
                                             String adminCode) {
        return new Administrator(name, email, passwordEncoder.hash(password), adminCode);
    }
}
