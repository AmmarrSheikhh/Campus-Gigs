
package com.campusgigs.util;

import org.mindrot.jbcrypt.BCrypt;

public final class PasswordHasher {

    private PasswordHasher() {}

    public static String hash(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(
                    "Password cannot be empty"
            );
        }

        return BCrypt.hashpw(raw, BCrypt.gensalt(12));
    }

    public static boolean verify(String raw, String hashed) {
        if (raw == null || hashed == null || hashed.isBlank()) {
            return false;
        }

        try {
            return BCrypt.checkpw(raw, hashed);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
