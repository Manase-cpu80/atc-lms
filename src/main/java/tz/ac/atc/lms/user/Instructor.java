package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@DiscriminatorValue("INSTRUCTOR")
public class Instructor extends User {
    @Column(unique = true)
    private String staffNumber;

    private String department;
    private String title;
    private String phone;
    private boolean approved = true;
    private Boolean demoAccount = false;

    protected Instructor() {}

    public Instructor(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    public Instructor(
            String name,
            String email,
            String passwordHash,
            String staffNumber,
            String department,
            String title,
            String phone,
            boolean approved) {
        super(name, email, passwordHash);
        this.staffNumber = staffNumber;
        this.department = department;
        this.title = title;
        this.phone = phone;
        this.approved = approved;
    }

    public Instructor(
            String name,
            String email,
            String passwordHash,
            String staffNumber,
            String department,
            String title,
            String phone,
            boolean approved,
            boolean demoAccount) {
        this(name, email, passwordHash, staffNumber, department, title, phone, approved);
        this.demoAccount = demoAccount;
    }

    public boolean isApproved() {
        return approved;
    }

    public String getStaffNumber() {
        return staffNumber;
    }

    public String getDepartment() {
        return department;
    }

    public String getTitle() {
        return title;
    }

    public String getPhone() {
        return phone;
    }

    public void updateAdminProfile(
            String staffNumber, String department, String title, String phone) {
        this.staffNumber = staffNumber;
        this.department = department;
        this.title = title;
        this.phone = phone;
    }

    public boolean isDemoAccount() {
        return Boolean.TRUE.equals(demoAccount);
    }

    public void approve() {
        this.approved = true;
    }

    @Override
    public String role() {
        return "INSTRUCTOR";
    }

    @Override
    public List<String> menu() {
        return List.of("My modules");
    }
}
