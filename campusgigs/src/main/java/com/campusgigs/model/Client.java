
package com.campusgigs.model;

import jakarta.persistence.*;

@Entity
@Table(name = "CLIENT_PROFILES")
@DiscriminatorValue("CLIENT")
@PrimaryKeyJoinColumn(name = "client_id")
public class Client extends User {

    @Column(length = 80)
    private String department;

    @Column(name = "campus_block", length = 50)
    private String campusBlock;

    protected Client() {}

    public Client(String name, String email, String hash,
                  String department, String campusBlock) {
        super(name, email, hash);
        this.department = department;
        this.campusBlock = campusBlock;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String v) {
        department = v;
    }

    public String getCampusBlock() {
        return campusBlock;
    }

    public void setCampusBlock(String v) {
        campusBlock = v;
    }

    @Override public String roleCode() { return "CLIENT"; }
    @Override public String dashboardRoute() { return "/client"; }
}
