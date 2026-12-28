package tz.ac.atc.lms.user;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.util.List;

@Entity
@DiscriminatorValue("PENDING")
public class PendingUser extends User {
    protected PendingUser() {}

    public PendingUser(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    @Override
    public String role() {
        return "PENDING";
    }

    @Override
    public List<String> menu() {
        return List.of();
    }
}
