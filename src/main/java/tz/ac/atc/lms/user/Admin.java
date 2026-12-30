package tz.ac.atc.lms.user;

import jakarta.persistence.*;
import java.util.List;

@Entity
@DiscriminatorValue("ADMIN")
public class Admin extends User {
    protected Admin() {}

    public Admin(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    @Override
    public String role() {
        return "ADMIN";
    }

    @Override
    public List<String> menu() {
        return List.of("Lecturer approvals", "Assign modules");
    }
}
