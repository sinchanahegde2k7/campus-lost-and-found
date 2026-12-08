package com.campus.lostfound;

import java.io.Serializable;

/**
 * Represents a campus user (STUDENT, FACULTY, or ADMIN).
 * Implements Serializable so user accounts can be saved to a file.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String name;
    private String email;
    private String passwordHash;
    private String role; // STUDENT, FACULTY, ADMIN
    private String usnOrEmpId;
    private String phone;

    public User(int id, String name, String email, String passwordHash,
                String role, String usnOrEmpId, String phone) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.usnOrEmpId = usnOrEmpId;
        this.phone = phone;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
    public String getUsnOrEmpId() { return usnOrEmpId; }
    public String getPhone() { return phone; }
}
