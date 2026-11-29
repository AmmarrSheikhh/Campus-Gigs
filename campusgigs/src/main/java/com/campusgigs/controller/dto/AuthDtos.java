package com.campusgigs.controller.dto;

public final class AuthDtos {
    private AuthDtos() {}
    public record RegisterRequest(String role, String fullName, String email,
                                  String password, String department, String campusBlock) {}
    public record LoginRequest(String email, String password) {}
    public record PasswordResetRequest(String email) {}
    public record PasswordResetConfirmRequest(String token, String password) {}
    public record ProfileRequest(String bio, java.math.BigDecimal hourlyRate,
                                 java.util.List<String> skills) {}
    public record SkillRequest(java.util.List<String> skills) {}
    public record SkillView(int skillId, String skillName) {}
    public record FreelancerProfileView(String bio, java.math.BigDecimal hourlyRate,
                                        java.util.List<SkillView> skills) {}
    public record AdminUserView(int userId, String fullName, String email, String role,
                                String status, java.math.BigDecimal tokenBalance,
                                java.time.LocalDateTime createdAt) {}
    public record GigActivityView(int gigId, String title, String status,
                                  java.time.LocalDateTime createdAt) {}
    public record LedgerActivityView(int entryId, Integer gigId, String type,
                                     java.math.BigDecimal amount,
                                     java.math.BigDecimal balanceAfter,
                                     java.time.LocalDateTime createdAt) {}
    public record AdminActivityView(java.util.List<GigActivityView> gigs,
                                    java.util.List<LedgerActivityView> transactions) {}
    public record StatusRequest(String status) {}
    public record FreelancerCardView(int userId, String fullName, String bio,
                                     java.math.BigDecimal hourlyRate,
                                     java.math.BigDecimal rating,
                                     java.util.List<SkillView> skills,
                                     java.time.LocalDateTime memberSince) {}
}
