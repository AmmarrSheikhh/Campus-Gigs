
package com.campusgigs.model;

import jakarta.persistence.*;

@Entity
@Table(name = "ADMINISTRATORS")
@DiscriminatorValue("ADMINISTRATOR")
@PrimaryKeyJoinColumn(name = "admin_id")
public class Administrator extends User {

    @Transient
    private String adminCode;

    protected Administrator() {}

    public Administrator(String name, String email, String hash) {
        super(name, email, hash);
    }

    public String getAdminCode() {
        return adminCode;
    }

    public void setAdminCode(String v) {
        adminCode = v;
    }

    @Override
    protected UserRole inferRole() {
        return UserRole.ADMINISTRATOR;
    }
}

