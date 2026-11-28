
package com.campusgigs.model;

import jakarta.persistence.*;

@Entity
@Table(name = "ADMIN_PROFILES")
@DiscriminatorValue("ADMINISTRATOR")
@PrimaryKeyJoinColumn(name = "admin_id")
public class Administrator extends User {

    @Column(name = "admin_code", length = 40, nullable = false)
    private String adminCode;

    protected Administrator() {}

    public Administrator(String name, String email, String hash, String adminCode) {
        super(name, email, hash);
        this.adminCode = adminCode;
    }

    public String getAdminCode() {
        return adminCode;
    }

    public void setAdminCode(String v) {
        adminCode = v;
    }

    @Override public String roleCode() { return "ADMINISTRATOR"; }
    @Override public String dashboardRoute() { return "/admin"; }
}

