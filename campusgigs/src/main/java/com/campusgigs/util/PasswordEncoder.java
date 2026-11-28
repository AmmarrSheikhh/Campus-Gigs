package com.campusgigs.util;

public interface PasswordEncoder {
    String hash(String rawPassword);
    boolean verify(String rawPassword, String encodedPassword);
}
