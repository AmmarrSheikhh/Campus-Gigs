
package com.campusgigs.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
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

    @Column(name = "token_balance", precision = 12, scale = 2, nullable = false,
            updatable = false)
    protected BigDecimal tokenBalance = new BigDecimal("1000.00");

    @Column(name = "account_status", length = 20, nullable = false)
    protected String accountStatus = "ACTIVE";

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

    public abstract String roleCode();

    public abstract String dashboardRoute();

    public BigDecimal getTokenBalance() {
        return tokenBalance;
    }
    public String getAccountStatus() { return accountStatus; }
    public void setAccountStatus(String status) {
        if (!"ACTIVE".equals(status) && !"SUSPENDED".equals(status)) {
            throw new IllegalArgumentException("Invalid account status");
        }
        accountStatus = status;
    }
    public boolean isActive() { return "ACTIVE".equals(accountStatus); }
    public void setActive(boolean active) {
        setAccountStatus(active ? "ACTIVE" : "SUSPENDED");
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
