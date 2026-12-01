package com.campusgigs.model;

/** Someone the signed-in user can chat with. role is CLIENT, FREELANCER or ADMINISTRATOR. */
public record ChatContact(int userId, String fullName, String role, boolean active) {}
