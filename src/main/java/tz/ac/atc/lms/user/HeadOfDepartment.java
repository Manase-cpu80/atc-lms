package tz.ac.atc.lms.user;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.util.List;

@Entity
@DiscriminatorValue("HEAD_OF_DEPARTMENT")
public class HeadOfDepartment extends User {
    @Column(name = "department")
    private String department;

    protected HeadOfDepartment() {}

    public HeadOfDepartment(String name, String email, String passwordHash, String department) {
        super(name, email, passwordHash);
        this.department = department;
    }

    public String getDepartment() {
        return department;
    }

    @Override
    public String role() {
        return "HEAD_OF_DEPARTMENT";
    }

    @Override
    public List<String> menu() {
        return List.of("My department");
    }

    @Override
    public String dashboardPath() {
        return "/hod";
    }
}
