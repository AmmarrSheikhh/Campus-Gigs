
package com.campusgigs.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "USERS")
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(
        name = "role",
        discriminatorType = DiscriminatorType.STRING
)
public abstract class User implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    protected int userId;

    @Column(name = "full_name", length = 100, nullable = false)
    protected String fullName;

    @Column(name = "email", length = 120, unique = true, nullable = false)
    protected String email;

    @Column(name = "password_hash", length = 255, nullable = false)
    protected String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", insertable = false, updatable = false)
    protected UserRole role;

    @Column(name = "token_balance", precision = 10, scale = 2, nullable = false)
    protected double tokenBalance = 500.0;

    @Column(name = "account_status", nullable = false)
    protected boolean isActive = true;

    @Column(name = "created_at", updatable = false, nullable = false)
    protected LocalDateTime createdAt = LocalDateTime.now();

    protected User() {}

    protected User(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public int getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String v) {
        fullName = v;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String v) {
        email = v;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String v) {
        passwordHash = v;
    }

    public UserRole getRole() {
        return role != null ? role : inferRole();
    }

    protected abstract UserRole inferRole();

    public double getTokenBalance() {
        return tokenBalance;
    }

    public void setTokenBalance(double v) {
        tokenBalance = v;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean v) {
        isActive = v;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
