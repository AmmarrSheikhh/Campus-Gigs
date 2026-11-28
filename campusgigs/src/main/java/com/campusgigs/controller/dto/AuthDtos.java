package com.campusgigs.controller.dto;

public final class AuthDtos {
    private AuthDtos() {}
    public record RegisterRequest(String role, String fullName, String email,
                                  String password, String department, String campusBlock) {}
    public record LoginRequest(String email, String password) {}
    public record ProfileRequest(String bio, java.math.BigDecimal hourlyRate,
                                 java.util.List<String> skills) {}
    public record StatusRequest(String status) {}
}
